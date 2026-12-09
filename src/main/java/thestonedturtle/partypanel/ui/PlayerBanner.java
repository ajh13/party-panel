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

import com.google.common.base.Strings;
import lombok.Getter;
import net.runelite.api.Constants;
import net.runelite.api.Skill;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.game.AlternateSprites;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;
import thestonedturtle.partypanel.data.PartyPlayer;

import javax.swing.Box;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class PlayerBanner extends JPanel
{
	private static final Dimension STAT_ICON_SIZE = new Dimension(18, 18);
	private static final Dimension ICON_SIZE = new Dimension(Constants.ITEM_SPRITE_WIDTH - 4, Constants.ITEM_SPRITE_HEIGHT);
	private static final BufferedImage EXPAND_ICON = ImageUtil.loadImageResource(PlayerPanel.class, "expand.png");
	private static final String SPECIAL_ATTACK_NAME = "Special Attack";
	private static final String RUN_ENERGY_NAME = "Run Energy";
	private static final int VENOM_THRESHOLD = 1000000;
	private static final BufferedImage HEART_DISEASE = ImageUtil.loadImageResource(AlternateSprites.class, AlternateSprites.DISEASE_HEART);
	private static final BufferedImage HEART_POISON = ImageUtil.loadImageResource(AlternateSprites.class, AlternateSprites.POISON_HEART);
	private static final BufferedImage HEART_VENOM = ImageUtil.loadImageResource(AlternateSprites.class, AlternateSprites.VENOM_HEART);

	@Getter
	private final JPanel statsPanel = new JPanel();
	private final JLabel iconLabel = new JLabel();
	private final Map<String, JLabel> statLabels = new HashMap<>();
	private final Map<String, JLabel> iconLabels = new HashMap<>();
	@Getter
	private final JLabel expandIcon = new JLabel();
	private final JLabel usernameLabel = new JLabel();
	private final JLabel worldLabel = new JLabel();
	private final JLabel spellbookIcon = new JLabel();

	private final ImageIcon expandIconUp;
	private final ImageIcon expandIconDown;
	private final PartyPlayer player;
	private final SpriteManager spriteManager;

	private String username;
	private int combatLevel = Integer.MIN_VALUE;
	private int world = -1;
	private int spellbook = Integer.MIN_VALUE;
	private BufferedImage avatar;
	private BufferedImage currentHeart;
	private boolean usingStamIcon;

	public PlayerBanner(final PartyPlayer player, boolean expanded, boolean displayWorld, SpriteManager spriteManager)
	{
		super();
		this.player = player;
		this.spriteManager = spriteManager;
		this.setLayout(new GridBagLayout());
		this.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 14, 75));
		this.setBorder(new EmptyBorder(2, 5, 2, 5));

		statsPanel.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH, 25));
		statsPanel.setLayout(new GridLayout(0, 4));
		statsPanel.setBorder(new EmptyBorder(5, 0, 0, 0));
		statsPanel.setOpaque(true);

		expandIconDown = new ImageIcon(EXPAND_ICON);
		expandIconUp = new ImageIcon(ImageUtil.rotateImage(EXPAND_ICON, Math.PI));
		setExpandIcon(expanded);

		worldLabel.setHorizontalTextPosition(JLabel.LEFT);
		worldLabel.setVisible(displayWorld);

		usingStamIcon = player.isStaminaActive();
		statsPanel.add(createIconPanel(SpriteID.Staticons.HITPOINTS, Skill.HITPOINTS.getName()));
		statsPanel.add(createIconPanel(SpriteID.Staticons.PRAYER, Skill.PRAYER.getName()));
		statsPanel.add(createIconPanel(SpriteID.OVERLAY_MULTIWAY, SPECIAL_ATTACK_NAME));
		statsPanel.add(createIconPanel(
				usingStamIcon ? SpriteID.OrbIcon.RUN_ICON_SLOWED_DEPLETION : SpriteID.OrbIcon.RUN,
				RUN_ENERGY_NAME)
		);

		createPanel();
		refresh();
	}

	// True = arrow up; False = arrow down
	public void setExpandIcon(boolean direction)
	{
		expandIcon.setIcon(direction ? expandIconUp : expandIconDown);
	}

	private void createPanel()
	{
		final GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.NORTHWEST;
		c.gridx = 0;
		c.gridy = 0;
		c.weightx = 0;
		c.weighty = 0;
		c.ipady = 4;

		// Add avatar label regardless of if one exists just to have UI matching
		iconLabel.setBorder(new MatteBorder(1, 1, 1, 1, ColorScheme.DARKER_GRAY_HOVER_COLOR));
		iconLabel.setPreferredSize(ICON_SIZE);
		iconLabel.setMinimumSize(ICON_SIZE);
		iconLabel.setOpaque(false);

		final GridBagConstraints iconConstraints = (GridBagConstraints) c.clone();
		iconConstraints.insets = new Insets(2, 0, 0, 0);
		add(iconLabel, iconConstraints);
		c.gridx++;

		final JPanel nameContainer = new JPanel(new GridLayout(2, 1));
		nameContainer.setBorder(new EmptyBorder(0, 5, 0, 0));
		nameContainer.setOpaque(false);

		final JPanel topRow = new JPanel(new BorderLayout());
		topRow.setOpaque(false);
		topRow.add(usernameLabel, BorderLayout.WEST);
		topRow.add(expandIcon, BorderLayout.EAST);

		final JPanel bottomRow = new JPanel(new BorderLayout());
		bottomRow.setOpaque(false);
		bottomRow.add(worldLabel, BorderLayout.WEST);
		bottomRow.add(spellbookIcon, BorderLayout.EAST);

		nameContainer.add(topRow);
		nameContainer.add(bottomRow);

		c.weightx = 1.0;
		c.fill = GridBagConstraints.HORIZONTAL;
		add(nameContainer, c);

		c.gridy++;
		c.weightx = 0;
		c.gridx = 0;
		c.gridwidth = 2;
		add(statsPanel, c);

		c.weighty = 1.0;
		add(Box.createGlue(), c);
	}

	public void updateAvatar()
	{
		final BufferedImage image = player.getMember() == null ? null : player.getMember().getAvatar();
		if (image != avatar)
		{
			avatar = image;
			iconLabel.setIcon(image == null ? null : new ImageIcon(ImageUtil.resizeImage(image, ICON_SIZE.width, ICON_SIZE.height)));
		}
	}

	public void refresh()
	{
		final String newName = player.getUsername();
		final boolean nameChanged = !Objects.equals(username, newName);
		final int newLevel = player.getStats() == null ? -1 : player.getStats().getCombatLevel();
		if (nameChanged || combatLevel != newLevel)
		{
			username = newName;
			combatLevel = newLevel;
			final String levelText = combatLevel < 0 ? "" : " (level-" + combatLevel + ")";
			usernameLabel.setText(Strings.isNullOrEmpty(username) ? "Not logged in" : username + levelText);
		}
		if (nameChanged || world != player.getWorld())
		{
			updateWorld(player.getWorld(), worldLabel.isVisible());
		}
		if (spellbook != player.getSpellbook())
		{
			updateSpellbookIcon(player.getSpellbook());
		}
		updateAvatar();
		updateHeart();
		setUsingStamIcon(player.isStaminaActive());
		statLabels.get(Skill.HITPOINTS.getName()).setText(String.valueOf(player.getSkillBoostedLevel(Skill.HITPOINTS)));
		statLabels.get(Skill.PRAYER.getName()).setText(String.valueOf(player.getSkillBoostedLevel(Skill.PRAYER)));
		statLabels.get(SPECIAL_ATTACK_NAME).setText(player.getStats() == null ? "0" : String.valueOf(player.getStats().getSpecialPercent()));
		statLabels.get(RUN_ENERGY_NAME).setText(player.getStats() == null ? "0" : String.valueOf(player.getStats().getRunEnergy()));
	}

	private JPanel createIconPanel(final int spriteID, final String name)
	{
		final JLabel iconLabel = new JLabel();
		iconLabel.setPreferredSize(STAT_ICON_SIZE);
		iconLabels.put(name, iconLabel);
		setSpriteIcon(name, spriteID);

		final JLabel textLabel = new JLabel();
		textLabel.setHorizontalAlignment(JLabel.CENTER);
		textLabel.setHorizontalTextPosition(JLabel.CENTER);
		statLabels.put(name, textLabel);

		final JPanel panel = new JPanel();
		panel.setLayout(new BorderLayout());
		panel.add(iconLabel, BorderLayout.WEST);
		panel.add(textLabel, BorderLayout.CENTER);
		panel.setOpaque(false);
		panel.setToolTipText(name);

		return panel;
	}

	private void setSpriteIcon(String statLabelKey, final int spriteID)
	{
		final JLabel label = iconLabels.get(statLabelKey);
		label.putClientProperty("spriteId", spriteID);
		spriteManager.getSpriteAsync(spriteID, 0, img ->
				SwingUtilities.invokeLater(() ->
				{
					if (Objects.equals(label.getClientProperty("spriteId"), spriteID))
					{
						final int padding = spriteID == SpriteID.Staticons.PRAYER ? 2 : 0;
						label.setIcon(new ImageIcon(ImageUtil.resizeImage(img, STAT_ICON_SIZE.width + padding, STAT_ICON_SIZE.height + padding)));
					}
				}));
	}

	private void updateHeart()
	{
		BufferedImage img = null;
		if (player.getPoison() >= VENOM_THRESHOLD)
		{
			img = HEART_VENOM;
		}
		else if (player.getPoison() > 0)
		{
			img = HEART_POISON;
		}
		else if (player.getDisease() > 0)
		{
			img = HEART_DISEASE;
		}
		if (img == currentHeart)
		{
			return;
		}
		currentHeart = img;
		if (currentHeart == null)
		{
			setSpriteIcon(Skill.HITPOINTS.getName(), SpriteID.Staticons.HITPOINTS);
		}
		else
		{
			final JLabel label = iconLabels.get(Skill.HITPOINTS.getName());
			label.putClientProperty("spriteId", null);
			label.setIcon(new ImageIcon(ImageUtil.resizeImage(img, STAT_ICON_SIZE.width, STAT_ICON_SIZE.height)));
		}
	}

	private void setUsingStamIcon(final boolean isStaminaPotted)
	{
		if (isStaminaPotted == usingStamIcon)
		{
			return;
		}

		usingStamIcon = isStaminaPotted;
		final int id = usingStamIcon ? SpriteID.OrbIcon.RUN_ICON_SLOWED_DEPLETION : SpriteID.OrbIcon.RUN;
		setSpriteIcon(RUN_ENERGY_NAME, id);
	}

	public void updateWorld(int world, boolean displayWorlds)
	{
		this.world = world;
		worldLabel.setVisible(displayWorlds);
		if (Strings.isNullOrEmpty(username))
		{
			worldLabel.setText("");
		}
		else
		{
			worldLabel.setText(world > 0 ? "World " + world : "Not logged in");
		}
	}

	private void updateSpellbookIcon(int spellbook)
	{
		this.spellbook = spellbook;
		int spriteID;
		String name;
		switch (spellbook)
		{
			case 3:
				spriteID = SpriteID.SideIcons.SPELLBOOK_ARCEUUS;
				name = "Arceuus Spellbook";
				break;
			case 2:
				spriteID = SpriteID.SideIcons.SPELLBOOK_LUNAR;
				name = "Lunar Spellbook";
				break;
			case 1:
				spriteID = SpriteID.SideIcons.SPELLBOOK_ANCIENT_MAGICKS;
				name = "Ancient Magick";
				break;
			case 0:
			default:
				spriteID = SpriteID.SideIcons.MAGIC;
				name = "Standard Spellbook";
		}
		spriteManager.getSpriteAsync(spriteID, 0, img ->
		{
			final BufferedImage resized = ImageUtil.resizeImage(img, 20, 20);
			SwingUtilities.invokeLater(() ->
			{
				if (this.spellbook == spellbook)
				{
					spellbookIcon.setIcon(new ImageIcon(resized));
				}
			});
		});
		spellbookIcon.setToolTipText(name);
	}
}
