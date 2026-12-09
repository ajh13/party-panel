/*
 * Copyright (c) 2020, TheStonedTurtle <https://github.com/TheStonedTurtle>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package thestonedturtle.partypanel.ui.skills;

import com.google.common.collect.ImmutableMap;
import java.awt.Color;
import java.awt.Dimension;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.api.Skill;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.PluginPanel;
import thestonedturtle.partypanel.data.PartyPlayer;

public class PlayerSkillsPanel extends JPanel
{
	// Insertion order matches the in-game skill grid, row by row.
	private static final Map<Skill, Integer> SKILL_SPRITES = ImmutableMap.<Skill, Integer>builder()
		.put(Skill.ATTACK, SpriteID.Staticons.ATTACK)
		.put(Skill.HITPOINTS, SpriteID.Staticons.HITPOINTS)
		.put(Skill.MINING, SpriteID.Staticons.MINING)
		.put(Skill.STRENGTH, SpriteID.Staticons.STRENGTH)
		.put(Skill.AGILITY, SpriteID.Staticons.AGILITY)
		.put(Skill.SMITHING, SpriteID.Staticons.SMITHING)
		.put(Skill.DEFENCE, SpriteID.Staticons.DEFENCE)
		.put(Skill.HERBLORE, SpriteID.Staticons.HERBLORE)
		.put(Skill.FISHING, SpriteID.Staticons.FISHING)
		.put(Skill.RANGED, SpriteID.Staticons.RANGED)
		.put(Skill.THIEVING, SpriteID.Staticons.THIEVING)
		.put(Skill.COOKING, SpriteID.Staticons.COOKING)
		.put(Skill.PRAYER, SpriteID.Staticons.PRAYER)
		.put(Skill.CRAFTING, SpriteID.Staticons.CRAFTING)
		.put(Skill.FIREMAKING, SpriteID.Staticons.FIREMAKING)
		.put(Skill.MAGIC, SpriteID.Staticons.MAGIC)
		.put(Skill.FLETCHING, SpriteID.Staticons.FLETCHING)
		.put(Skill.WOODCUTTING, SpriteID.Staticons.WOODCUTTING)
		.put(Skill.RUNECRAFT, SpriteID.Staticons2.RUNECRAFT)
		.put(Skill.SLAYER, SpriteID.Staticons2.SLAYER)
		.put(Skill.FARMING, SpriteID.Staticons2.FARMING)
		.put(Skill.CONSTRUCTION, SpriteID.Staticons2.CONSTRUCTION)
		.put(Skill.HUNTER, SpriteID.Staticons2.HUNTER)
		.put(Skill.SAILING, SpriteID.Staticons2.SAILING)
		.build();

	static final Dimension PANEL_SIZE = new Dimension(PluginPanel.PANEL_WIDTH - 14, 296);

	private final PartyPlayer player;
	private final Map<Skill, SkillPanelSlot> slots = new EnumMap<>(Skill.class);
	private final TotalPanelSlot totalLevelPanel;

	public PlayerSkillsPanel(final PartyPlayer player, final boolean displayVirtualLevels, final SpriteManager spriteManager)
	{
		super(new DynamicGridLayout(2, 1));
		this.player = player;
		setMinimumSize(PANEL_SIZE);
		setPreferredSize(PANEL_SIZE);
		setBackground(new Color(62, 53, 41));

		final JPanel grid = new JPanel(new DynamicGridLayout(8, 3, 2, 0));
		grid.setBackground(getBackground());
		SKILL_SPRITES.forEach((skill, spriteId) ->
		{
			final SkillPanelSlot slot = new SkillPanelSlot();
			slot.setToolTipText(skill.getName());
			slots.put(skill, slot);
			grid.add(slot);
			spriteManager.getSpriteAsync(spriteId, 0, img -> SwingUtilities.invokeLater(() -> slot.initImages(img, spriteManager)));
		});
		add(grid);
		totalLevelPanel = new TotalPanelSlot(spriteManager);
		add(totalLevelPanel);
		refresh(displayVirtualLevels);
	}

	public void refresh(boolean displayVirtualLevels)
	{
		int total = 0;
		for (Map.Entry<Skill, SkillPanelSlot> entry : slots.entrySet())
		{
			final Skill skill = entry.getKey();
			final int startingLevel = skill == Skill.HITPOINTS ? 10 : 1;
			final int base = player.getStats() == null ? startingLevel : player.getSkillRealLevel(skill, displayVirtualLevels);
			final int boosted = player.getStats() == null ? startingLevel : player.getSkillBoostedLevel(skill);
			entry.getValue().updateBaseLevel(base);
			entry.getValue().updateBoostedLevel(boosted);
			total += base;
		}
		totalLevelPanel.updateTotalLevel(total);
	}
}
