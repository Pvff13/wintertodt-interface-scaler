package com.wintertodtinterfacescaler;

import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
	name = "Wintertodt Interface Scaler",
	description = "Scales the warmth bar, the Wintertodt's energy bar and the points/brazier display separately",
	tags = {"wintertodt", "interface", "scale", "resize", "warmth", "energy", "brazier", "points", "hud"}
)
public class WintertodtInterfaceScalerPlugin extends Plugin
{
	// The interface's unscaled layout. These are constants rather than values read from the live
	// widgets, so that applying a scale twice can never compound.
	static final int BAR_WIDTH = 200;
	static final int BAR_HEIGHT = 15;
	private static final int BRAZIER_SIZE = 100;
	private static final int BRAZIER_GAP = 2;
	private static final int ARROW_ZOOM = 4746;

	// widget id, x, y, width, height; all inside the 100x100 brazier layer
	private static final int[][] BRAZIER_PARTS = {
		{InterfaceID.WintStatus.BRAZIER_CENTER, 0, 0, 52, 52},
		{InterfaceID.WintStatus.NORTH_ARROW, 0, 25, 32, 32},
		{InterfaceID.WintStatus.POINTS, 25, 50, 50, 25},
		{InterfaceID.WintStatus.PYRO1, 0, 0, 24, 24},
		{InterfaceID.WintStatus.PYRO2, 0, 0, 24, 24},
		{InterfaceID.WintStatus.PYRO3, 0, 0, 24, 24},
		{InterfaceID.WintStatus.PYRO4, 0, 0, 24, 24},
		{InterfaceID.WintStatus.BRAZIER1, 10, 10, 24, 24},
		{InterfaceID.WintStatus.BRAZIER2, 10, 10, 24, 24},
		{InterfaceID.WintStatus.BRAZIER3, 10, 10, 24, 24},
		{InterfaceID.WintStatus.BRAZIER4, 10, 10, 24, 24},
	};

	// these fill, or are a fraction of, their parent: they only need recalculating (parents first)
	private static final int[] WARMTH_CHILDREN = {
		InterfaceID.WintStatus.WARMTH_BAR_BACK,
		InterfaceID.WintStatus.WARMTH_BAR,
		InterfaceID.WintStatus.WARMTH_BAR_BORDER,
		InterfaceID.WintStatus.WARMTH_TITLE,
	};
	private static final int[] ENERGY_CHILDREN = {
		InterfaceID.WintStatus.ENERGY_BAR_BACK,
		InterfaceID.WintStatus.ENERGY_BAR,
		InterfaceID.WintStatus.BAR_BORDER,
		InterfaceID.WintStatus.ENERGY_TITLE,
	};

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ScaledTextOverlay overlay;

	@Inject
	private WintertodtInterfaceScalerConfig config;

	// labels hidden for the frame being drawn, because the overlay draws them scaled instead
	private final List<Widget> hiddenLabels = new ArrayList<>();

	@Provides
	WintertodtInterfaceScalerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(WintertodtInterfaceScalerConfig.class);
	}

	@Override
	protected void startUp()
	{
		overlayManager.add(overlay);
		clientThread.invokeLater(this::applyConfig);
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		clientThread.invokeLater(() ->
		{
			restoreLabels();
			apply(1, 1, 1);
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (WintertodtInterfaceScalerConfig.GROUP.equals(event.getGroup()))
		{
			clientThread.invokeLater(this::applyConfig);
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.WINT_STATUS)
		{
			applyConfig();
		}
	}

	// Game fonts come in fixed sizes, so the labels of scaled parts are drawn by the overlay. The
	// real ones are only hidden while a frame is drawn: the client skips the timers of hidden
	// widgets, and the energy label's timer runs the countdown between rounds.
	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		restoreLabels();
		hideLabel(InterfaceID.WintStatus.WARMTH_TITLE, warmthScale());
		hideLabel(InterfaceID.WintStatus.ENERGY_TITLE, energyScale());
		hideLabel(InterfaceID.WintStatus.POINTS, brazierScale());
	}

	// in case the interface was not drawn, and so the overlay did not restore the labels
	@Subscribe
	public void onClientTick(ClientTick event)
	{
		restoreLabels();
	}

	private void hideLabel(int id, double scale)
	{
		if (scale == 1)
		{
			return;
		}
		Widget label = client.getWidget(id);
		if (label != null && !label.isHidden())
		{
			label.setHidden(true);
			hiddenLabels.add(label);
		}
	}

	List<Widget> getHiddenLabels()
	{
		return hiddenLabels;
	}

	void restoreLabels()
	{
		for (Widget label : hiddenLabels)
		{
			label.setHidden(false);
		}
		hiddenLabels.clear();
	}

	double warmthScale()
	{
		return toFactor(config.warmthScale());
	}

	double energyScale()
	{
		return toFactor(config.energyScale());
	}

	double brazierScale()
	{
		return toFactor(config.brazierScale());
	}

	private static double toFactor(int percent)
	{
		return Math.max(WintertodtInterfaceScalerConfig.MIN_SCALE,
			Math.min(WintertodtInterfaceScalerConfig.MAX_SCALE, percent)) / 100.0;
	}

	private void applyConfig()
	{
		apply(warmthScale(), energyScale(), brazierScale());
	}

	private void apply(double warmth, double energy, double brazier)
	{
		if (client.getWidget(InterfaceID.WintStatus.STATUS) == null)
		{
			return;
		}

		int warmthWidth = scaled(BAR_WIDTH, warmth);
		int warmthHeight = scaled(BAR_HEIGHT, warmth);
		int energyWidth = scaled(BAR_WIDTH, energy);
		int energyHeight = scaled(BAR_HEIGHT, energy);
		int brazierSize = scaled(BRAZIER_SIZE, brazier);

		// everything is clipped to this layer, so it has to fit all three parts
		int width = Math.max(Math.max(warmthWidth, energyWidth), brazierSize);
		int height = warmthHeight + energyHeight + BRAZIER_GAP + brazierSize;
		resize(InterfaceID.WintStatus.STATUS, 0, 0, width, height);

		// this layer's width is "parent width minus value"
		resize(InterfaceID.WintStatus.WARMTH, 0, 0, width - warmthWidth, warmthHeight);
		resize(InterfaceID.WintStatus.WARMTH_BAR_LAYER, 0, 0, warmthWidth, warmthHeight);
		revalidate(WARMTH_CHILDREN);

		resize(InterfaceID.WintStatus.ENERGY, 0, warmthHeight, energyWidth, energyHeight);
		resize(InterfaceID.WintStatus.ENERGY_BAR_LAYER, 0, 0, 0, energyHeight);
		revalidate(ENERGY_CHILDREN);

		// anchored to the bottom of the status layer
		resize(InterfaceID.WintStatus.BRAZIER_LAYER, 0, 0, brazierSize, brazierSize);
		for (int[] part : BRAZIER_PARTS)
		{
			resize(part[0], scaled(part[1], brazier), scaled(part[2], brazier),
				scaled(part[3], brazier), scaled(part[4], brazier));
		}
		Widget arrow = client.getWidget(InterfaceID.WintStatus.NORTH_ARROW);
		if (arrow != null)
		{
			// zoom is the distance to the model, so a smaller value is a bigger arrow
			arrow.setModelZoom(scaled(ARROW_ZOOM, 1 / brazier));
		}
	}

	private static int scaled(int value, double scale)
	{
		return (int) Math.round(value * scale);
	}

	private void resize(int id, int x, int y, int width, int height)
	{
		Widget widget = client.getWidget(id);
		if (widget == null)
		{
			return;
		}
		widget.setOriginalX(x);
		widget.setOriginalY(y);
		widget.setOriginalWidth(width);
		widget.setOriginalHeight(height);
		widget.revalidate();
	}

	private void revalidate(int[] ids)
	{
		for (int id : ids)
		{
			Widget widget = client.getWidget(id);
			if (widget != null)
			{
				widget.revalidate();
			}
		}
	}
}
