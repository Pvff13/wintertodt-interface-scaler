package com.wintertodtinterfacescaler;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(WintertodtInterfaceScalerConfig.GROUP)
public interface WintertodtInterfaceScalerConfig extends Config
{
	String GROUP = "wintertodtinterfacescaler";
	int MIN_SCALE = 50;
	int MAX_SCALE = 500;

	@Range(min = MIN_SCALE, max = MAX_SCALE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "warmthScale",
		name = "Warmth bar",
		description = "Size of the 'Your Warmth' bar. 100% is the normal size.",
		position = 0
	)
	default int warmthScale()
	{
		return 150;
	}

	@Range(min = MIN_SCALE, max = MAX_SCALE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "energyScale",
		name = "Energy bar",
		description = "Size of the 'Wintertodt's Energy' bar. 100% is the normal size.",
		position = 1
	)
	default int energyScale()
	{
		return 150;
	}

	@Range(min = MIN_SCALE, max = MAX_SCALE)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "brazierScale",
		name = "Points & braziers",
		description = "Size of the points orb with the four braziers around it. 100% is the normal size.",
		position = 2
	)
	default int brazierScale()
	{
		return 150;
	}
}
