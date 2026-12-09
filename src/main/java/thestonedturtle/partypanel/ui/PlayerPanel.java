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
package thestonedturtle.partypanel.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import lombok.Getter;
import net.runelite.api.gameval.SpriteID.SideiconsInterface;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.party.messages.PartyData;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import net.runelite.client.util.ImageUtil;
import thestonedturtle.partypanel.PartyPanelConfig;
import thestonedturtle.partypanel.data.PartyPlayer;
import thestonedturtle.partypanel.data.events.PartyBatchedChange;
import thestonedturtle.partypanel.ui.equipment.PlayerEquipmentPanel;
import thestonedturtle.partypanel.ui.prayer.PlayerPrayerPanel;
import thestonedturtle.partypanel.ui.skills.PlayerSkillsPanel;

public class PlayerPanel extends JPanel
{
	private static final int TAB_ICON_SIZE = 24;
	private static final ImageIcon EMPTY_TAB_ICON = new ImageIcon(new BufferedImage(TAB_ICON_SIZE, TAB_ICON_SIZE, BufferedImage.TYPE_INT_ARGB));
	private static final Border COLLAPSED_BORDER = new MatteBorder(2, 2, 2, 2, new Color(87, 80, 64));
	private static final Border EXPANDED_BORDER = new CompoundBorder(COLLAPSED_BORDER, new EmptyBorder(0, 0, 5, 0));

	private final PartyPlayer player;
	private final PartyPanelConfig config;
	private final SpriteManager spriteManager;
	@Getter
	private final PlayerBanner banner;
	private final PlayerInventoryPanel inventoryPanel;
	private final PlayerEquipmentPanel equipmentPanel;
	private final PlayerSkillsPanel skillsPanel;
	private final PlayerPrayerPanel prayersPanel;

	private final JPanel details = new JPanel(new BorderLayout());
	private final MaterialTabGroup tabs;
	private final MaterialTab inventoryTab;
	private final MaterialTab equipmentTab;
	private final MaterialTab prayerTab;
	private final MaterialTab skillsTab;

	public PlayerPanel(final PartyPlayer player, final PartyPanelConfig config,
		final SpriteManager spriteManager, final ItemManager itemManager)
	{
		super(new BorderLayout());
		this.player = player;
		this.config = config;
		this.spriteManager = spriteManager;
		banner = new PlayerBanner(player, config.autoExpandMembers(), config.displayPlayerWorlds(), spriteManager);
		inventoryPanel = new PlayerInventoryPanel(player.getInventory(), player.getRunesInPouch(), itemManager);
		equipmentPanel = new PlayerEquipmentPanel(player, spriteManager, itemManager);
		skillsPanel = new PlayerSkillsPanel(player, config.displayVirtualLevels(), spriteManager);
		prayersPanel = new PlayerPrayerPanel(player, spriteManager);

		final JPanel view = new JPanel();
		view.setBorder(new EmptyBorder(5, 5, 0, 5));
		tabs = new MaterialTabGroup(view);
		tabs.setBorder(new EmptyBorder(10, 0, 4, 0));
		inventoryTab = addTab(SideiconsInterface.INVENTORY, "Inventory", inventoryPanel, this::refreshInventory);
		equipmentTab = addTab(SideiconsInterface.EQUIPMENT, "Equipment", equipmentPanel, equipmentPanel::refresh);
		prayerTab = addTab(SideiconsInterface.PRAYER, "Prayers", prayersPanel, prayersPanel::refresh);
		skillsTab = addTab(SideiconsInterface.STATS, "Skills", skillsPanel, this::updateDisplayVirtualLevels);

		details.add(tabs, BorderLayout.NORTH);
		details.add(view, BorderLayout.CENTER);
		add(banner, BorderLayout.NORTH);
		add(details, BorderLayout.CENTER);
		setExpanded(config.autoExpandMembers());
		installBannerListener();
	}

	private MaterialTab addTab(int spriteId, String tooltip, JPanel panel, Runnable refresh)
	{
		final MaterialTab tab = new MaterialTab(EMPTY_TAB_ICON, tabs, panel);
		tab.setToolTipText(tooltip);
		tab.setOnSelectEvent(() ->
		{
			refresh.run();
			return true;
		});
		tabs.addTab(tab);
		spriteManager.getSpriteAsync(spriteId, 0, img -> SwingUtilities.invokeLater(() ->
			tab.setIcon(new ImageIcon(ImageUtil.resizeImage(img, TAB_ICON_SIZE, TAB_ICON_SIZE)))));
		return tab;
	}

	private void installBannerListener()
	{
		final JPanel stats = banner.getStatsPanel();
		final MouseAdapter listener = new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (SwingUtilities.isLeftMouseButton(e))
				{
					setExpanded(!details.isVisible());
				}
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				banner.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				stats.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				banner.setBackground(ColorScheme.DARK_GRAY_COLOR);
				stats.setBackground(ColorScheme.DARK_GRAY_COLOR);
			}
		};
		banner.addMouseListener(listener);
		for (Component stat : stats.getComponents())
		{
			stat.addMouseListener(listener);
		}
	}

	public void setExpanded(boolean expanded)
	{
		banner.setExpandIcon(expanded);
		setBorder(expanded ? EXPANDED_BORDER : COLLAPSED_BORDER);
		details.setVisible(expanded);
		if (expanded && !tabs.select(inventoryTab))
		{
			// Selecting the current tab does not invoke its refresh callback.
			refreshInventory();
		}
		revalidate();
		repaint();
	}

	private boolean isTabOpen(MaterialTab tab)
	{
		return details.isVisible() && tab.isSelected();
	}

	public void update(PartyData change)
	{
		banner.refresh();
		if (isTabOpen(inventoryTab) && (change.getInv() != null || change.getRunePouch() != null))
		{
			refreshInventory();
		}
		// A quiver may be worn or carried in inventory.
		if (isTabOpen(equipmentTab) && (change.getInv() != null || change.getWorn() != null || change.getQuiver() != null))
		{
			equipmentPanel.refresh();
		}
		final boolean levelsChanged = change.getStatBase() != null || change.getStatBoost() != null;
		if (isTabOpen(skillsTab) && levelsChanged)
		{
			updateDisplayVirtualLevels();
		}
		if (isTabOpen(prayerTab) && (levelsChanged || change.getPrayers() != null))
		{
			prayersPanel.refresh();
		}
	}

	public void update(PartyBatchedChange change)
	{
		banner.refresh();
		if (isTabOpen(prayerTab) && (change.getAp() != null || change.getUp() != null))
		{
			prayersPanel.refresh();
		}
	}

	private void refreshInventory()
	{
		inventoryPanel.updateInventory(player.getInventory(), player.getRunesInPouch());
	}

	public void updateDisplayVirtualLevels()
	{
		skillsPanel.refresh(config.displayVirtualLevels());
	}

	public void updateDisplayPlayerWorlds()
	{
		banner.setWorldVisible(config.displayPlayerWorlds());
	}
}
