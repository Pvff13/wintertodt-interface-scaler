package com.wintertodtinterfacescaler;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.inject.Inject;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

/**
 * Draws the labels of the scaled parts in place of the real ones.
 */
class ScaledTextOverlay extends Overlay
{
	// vertical metrics of the game's small font, matched against the unscaled interface
	private static final int LINE_HEIGHT = 10;
	private static final int BASELINE = 12;
	private static final int TEXT_HEIGHT = 15;

	private final WintertodtInterfaceScalerPlugin plugin;

	@Inject
	ScaledTextOverlay(WintertodtInterfaceScalerPlugin plugin)
	{
		super(plugin);
		this.plugin = plugin;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.MANUAL);
		// right after the interface itself, so windows opened over it also cover the text
		drawAfterInterface(InterfaceID.WINT_STATUS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		for (Widget label : plugin.getHiddenLabels())
		{
			// the label is hidden right now, so place it relative to its (visible) parent
			Widget parent = label.getParent();
			if (parent == null || parent.isHidden() || label.getText() == null)
			{
				continue;
			}
			Rectangle area = new Rectangle(parent.getBounds());
			area.translate(label.getRelativeX(), label.getRelativeY());
			area.setSize(label.getWidth(), label.getHeight());
			drawText(graphics, label.getText(), area, scaleOf(label), new Color(label.getTextColor()),
				label.getTextShadowed());
		}
		plugin.restoreLabels();
		return null;
	}

	private double scaleOf(Widget label)
	{
		switch (label.getId())
		{
			case InterfaceID.WintStatus.WARMTH_TITLE:
				return plugin.warmthScale();
			case InterfaceID.WintStatus.ENERGY_TITLE:
				return plugin.energyScale();
			default:
				return plugin.brazierScale();
		}
	}

	static void drawText(Graphics2D graphics, String text, Rectangle area, double scale, Color color, boolean shadow)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			g.setFont(FontManager.getRunescapeSmallFont());
			FontMetrics metrics = g.getFontMetrics();

			// lay the text out at its normal size and let the transform scale it
			g.translate(area.x, area.y);
			g.scale(scale, scale);
			double width = area.width / scale;
			double height = area.height / scale;

			String[] lines = text.split("<br>");
			double textHeight = TEXT_HEIGHT + LINE_HEIGHT * (lines.length - 1);
			float y = (float) ((height - textHeight) / 2 + BASELINE);
			for (String line : lines)
			{
				String plain = Text.removeTags(line);
				float x = (float) Math.floor((width - metrics.stringWidth(plain)) / 2);
				if (shadow)
				{
					g.setColor(Color.BLACK);
					g.drawString(plain, x + 1, y + 1);
				}
				g.setColor(color);
				g.drawString(plain, x, y);
				y += LINE_HEIGHT;
			}
		}
		finally
		{
			g.dispose();
		}
	}
}
