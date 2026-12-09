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
package thestonedturtle.partypanel.ui.equipment;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.SpriteID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;
import thestonedturtle.partypanel.data.GameItem;
import thestonedturtle.partypanel.data.PartyPlayer;
import static java.awt.GridBagConstraints.CENTER;
import static java.awt.GridBagConstraints.EAST;
import static java.awt.GridBagConstraints.WEST;

public class PlayerEquipmentPanel extends JPanel
{
	private static final BufferedImage PANEL_BACKGROUND = ImageUtil.loadImageResource(PlayerEquipmentPanel.class, "equipment-bars.png");
	private static final Dimension PANEL_SIZE = new Dimension(PluginPanel.PANEL_WIDTH - 14, 296);

	// Used to offset the weapon/shield and glove/ring slots
	private static final Border BORDER_LEFT = new EmptyBorder(0, 15, 0, 0);
	private static final Border BORDER_RIGHT = new EmptyBorder(0, 0, 0, 15);

	private final Map<EquipmentInventorySlot, EquipmentPanelSlot> wornSlots = new EnumMap<>(EquipmentInventorySlot.class);
	private EquipmentPanelSlot quiverSlot;

	private final ItemManager itemManager;
	private final SpriteManager spriteManager;
	private final PartyPlayer player;

	public PlayerEquipmentPanel(final PartyPlayer player, final SpriteManager spriteManager, final ItemManager itemManager)
	{
		super();

		this.player = player;
		this.spriteManager = spriteManager;
		this.itemManager = itemManager;

		this.setMinimumSize(PANEL_SIZE);
		this.setPreferredSize(PANEL_SIZE);
		this.setLayout(new GridBagLayout());
		this.setBackground(new Color(62, 53, 41));

		spriteManager.getSpriteAsync(SpriteID.EQUIPMENT_SLOT_TILE, 0, img -> SwingUtilities.invokeLater(() -> createPanel(img)));
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		super.paintComponent(g);
		Graphics2D g2d = (Graphics2D) g;
		final int x = (this.getWidth() - PANEL_BACKGROUND.getWidth()) / 2;
		final int y = (this.getHeight() - PANEL_BACKGROUND.getHeight()) / 2;
		g2d.drawImage(PANEL_BACKGROUND, x, y, null);
	}

	private void createPanel(final BufferedImage background)
	{
		wornSlots.put(EquipmentInventorySlot.HEAD, addSlot(background, SpriteID.EQUIPMENT_SLOT_HEAD, 1, 0, CENTER, null));
		quiverSlot = addSlot(background, SpriteID.EQUIPMENT_SLOT_AMMUNITION, 2, 0, WEST, null);

		wornSlots.put(EquipmentInventorySlot.CAPE, addSlot(background, SpriteID.EQUIPMENT_SLOT_CAPE, 0, 1, EAST, null));
		wornSlots.put(EquipmentInventorySlot.AMULET, addSlot(background, SpriteID.EQUIPMENT_SLOT_NECK, 1, 1, CENTER, null));
		wornSlots.put(EquipmentInventorySlot.AMMO, addSlot(background, SpriteID.EQUIPMENT_SLOT_AMMUNITION, 2, 1, WEST, null));

		wornSlots.put(EquipmentInventorySlot.WEAPON, addSlot(background, SpriteID.EQUIPMENT_SLOT_WEAPON, 0, 2, CENTER, BORDER_RIGHT));
		wornSlots.put(EquipmentInventorySlot.BODY, addSlot(background, SpriteID.EQUIPMENT_SLOT_TORSO, 1, 2, CENTER, null));
		wornSlots.put(EquipmentInventorySlot.SHIELD, addSlot(background, SpriteID.EQUIPMENT_SLOT_SHIELD, 2, 2, CENTER, BORDER_LEFT));

		wornSlots.put(EquipmentInventorySlot.LEGS, addSlot(background, SpriteID.EQUIPMENT_SLOT_LEGS, 1, 3, CENTER, null));

		wornSlots.put(EquipmentInventorySlot.GLOVES, addSlot(background, SpriteID.EQUIPMENT_SLOT_HANDS, 0, 4, CENTER, BORDER_RIGHT));
		wornSlots.put(EquipmentInventorySlot.BOOTS, addSlot(background, SpriteID.EQUIPMENT_SLOT_FEET, 1, 4, CENTER, null));
		wornSlots.put(EquipmentInventorySlot.RING, addSlot(background, SpriteID.EQUIPMENT_SLOT_RING, 2, 4, CENTER, BORDER_LEFT));
		refresh();
		revalidate();
		repaint();
	}

	private EquipmentPanelSlot addSlot(final BufferedImage background, final int spriteID,
		final int column, final int row, final int anchor, final Border border)
	{
		final GridBagConstraints c = new GridBagConstraints();
		c.gridx = column;
		c.gridy = row;
		c.ipadx = 4;
		c.ipady = 3;
		c.anchor = anchor;
		final EquipmentPanelSlot panel = new EquipmentPanelSlot(background);
		panel.setBorder(border);
		add(panel, c);
		spriteManager.getSpriteAsync(spriteID, 0, img -> SwingUtilities.invokeLater(() -> panel.setPlaceholder(img)));
		return panel;
	}

	public void refresh()
	{
		final GameItem[] equipment = player.getEquipment();
		wornSlots.forEach((slot, panel) ->
		{
			final int index = slot.getSlotIdx();
			panel.setGameItem(index < equipment.length ? equipment[index] : null, itemManager);
		});
		if (quiverSlot != null)
		{
			quiverSlot.setVisible(player.getQuiver().isSlotVisible());
			quiverSlot.setGameItem(player.getQuiver().getQuiverAmmo(), itemManager);
		}
	}
}
