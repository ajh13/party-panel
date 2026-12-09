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
import java.util.Objects;

public class PlayerBanner extends JPanel
{
	private static final int STAT_ICON_SIZE = 18;
	private static final Dimension AVATAR_SIZE = new Dimension(Constants.ITEM_SPRITE_WIDTH - 4, Constants.ITEM_SPRITE_HEIGHT);
	private static final ImageIcon EXPAND_ICON_DOWN;
	private static final ImageIcon EXPAND_ICON_UP;
	private static final int VENOM_THRESHOLD = 1000000;
	private static final ImageIcon HEART_DISEASE = loadHeart(AlternateSprites.DISEASE_HEART);
	private static final ImageIcon HEART_POISON = loadHeart(AlternateSprites.POISON_HEART);
	private static final ImageIcon HEART_VENOM = loadHeart(AlternateSprites.VENOM_HEART);

	static
	{
		final BufferedImage arrow = ImageUtil.loadImageResource(PlayerPanel.class, "expand.png");
		EXPAND_ICON_DOWN = new ImageIcon(arrow);
		EXPAND_ICON_UP = new ImageIcon(ImageUtil.rotateImage(arrow, Math.PI));
	}

	private final JLabel avatarLabel = new JLabel();
	private final JLabel expandIcon = new JLabel();
	private final JLabel usernameLabel = new JLabel();
	private final JLabel worldLabel = new JLabel();
	private final SpriteLabel spellbookIcon = new SpriteLabel(20);

	@Getter
	private final JPanel statsPanel = new JPanel(new GridLayout(0, 4));
	private final JLabel hitpoints = new JLabel();
	private final JLabel prayer = new JLabel();
	private final JLabel specialAttack = new JLabel();
	private final JLabel runEnergy = new JLabel();
	private final SpriteLabel heartIcon;
	private final SpriteLabel runIcon;
	private final PartyPlayer player;
	private final SpriteManager spriteManager;

	private String username;
	private int combatLevel = Integer.MIN_VALUE;
	private int world = -1;
	private BufferedImage avatar;

	public PlayerBanner(final PartyPlayer player, boolean expanded, boolean displayWorld, SpriteManager spriteManager)
	{
		super(new GridBagLayout());
		this.player = player;
		this.spriteManager = spriteManager;
		this.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 14, 75));
		this.setBorder(new EmptyBorder(2, 5, 2, 5));

		statsPanel.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH, 25));
		statsPanel.setBorder(new EmptyBorder(5, 0, 0, 0));
		statsPanel.setOpaque(true);

		setExpandIcon(expanded);

		worldLabel.setHorizontalTextPosition(JLabel.LEFT);
		worldLabel.setVisible(displayWorld);

		heartIcon = addStat(hitpoints, Skill.HITPOINTS.getName(), STAT_ICON_SIZE);
		addStat(prayer, Skill.PRAYER.getName(), STAT_ICON_SIZE + 2).setSprite(SpriteID.Staticons.PRAYER);
		addStat(specialAttack, "Special Attack", STAT_ICON_SIZE).setSprite(SpriteID.OVERLAY_MULTIWAY);
		runIcon = addStat(runEnergy, "Run Energy", STAT_ICON_SIZE);

		createPanel();
		refresh();
	}

	public void setExpandIcon(boolean expanded)
	{
		expandIcon.setIcon(expanded ? EXPAND_ICON_UP : EXPAND_ICON_DOWN);
	}

	private void createPanel()
	{
		final GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.NORTHWEST;
		c.gridx = 0;
		c.gridy = 0;
		c.ipady = 4;

		avatarLabel.setBorder(new MatteBorder(1, 1, 1, 1, ColorScheme.DARKER_GRAY_HOVER_COLOR));
		avatarLabel.setPreferredSize(AVATAR_SIZE);
		avatarLabel.setMinimumSize(AVATAR_SIZE);

		final GridBagConstraints iconConstraints = (GridBagConstraints) c.clone();
		iconConstraints.insets = new Insets(2, 0, 0, 0);
		add(avatarLabel, iconConstraints);
		c.gridx++;

		final JPanel nameContainer = new JPanel(new GridLayout(2, 1));
		nameContainer.setBorder(new EmptyBorder(0, 5, 0, 0));
		nameContainer.setOpaque(false);

		nameContainer.add(headerRow(usernameLabel, expandIcon));
		nameContainer.add(headerRow(worldLabel, spellbookIcon));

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

	private static JPanel headerRow(JLabel left, JLabel right)
	{
		final JPanel row = new JPanel(new BorderLayout());
		row.setOpaque(false);
		row.add(left, BorderLayout.WEST);
		row.add(right, BorderLayout.EAST);
		return row;
	}

	public void updateAvatar()
	{
		final BufferedImage image = player.getMember() == null ? null : player.getMember().getAvatar();
		if (image != avatar)
		{
			avatar = image;
			avatarLabel.setIcon(image == null ? null : new ImageIcon(ImageUtil.resizeImage(image, AVATAR_SIZE.width, AVATAR_SIZE.height)));
		}
	}

	public void refresh()
	{
		updateIdentity();
		updateSpellbookIcon(player.getSpellbook());
		updateAvatar();
		updateHeart();
		runIcon.setSprite(player.isStaminaActive() ? SpriteID.OrbIcon.RUN_ICON_SLOWED_DEPLETION : SpriteID.OrbIcon.RUN);
		hitpoints.setText(String.valueOf(player.getSkillBoostedLevel(Skill.HITPOINTS)));
		prayer.setText(String.valueOf(player.getSkillBoostedLevel(Skill.PRAYER)));
		specialAttack.setText(player.getStats() == null ? "0" : String.valueOf(player.getStats().getSpecialPercent()));
		runEnergy.setText(player.getStats() == null ? "0" : String.valueOf(player.getStats().getRunEnergy()));
	}

	private void updateIdentity()
	{
		final String name = player.getUsername();
		final int level = player.getStats() == null ? -1 : player.getStats().getCombatLevel();
		if (Objects.equals(username, name) && combatLevel == level && world == player.getWorld())
		{
			return;
		}

		username = name;
		combatLevel = level;
		world = player.getWorld();
		if (Strings.isNullOrEmpty(username))
		{
			usernameLabel.setText("Not logged in");
			worldLabel.setText("");
			return;
		}

		usernameLabel.setText(combatLevel < 0 ? username : username + " (level-" + combatLevel + ")");
		worldLabel.setText(world > 0 ? "World " + world : "Not logged in");
	}

	private SpriteLabel addStat(JLabel value, String name, int size)
	{
		final SpriteLabel icon = new SpriteLabel(size);
		icon.setPreferredSize(new Dimension(STAT_ICON_SIZE, STAT_ICON_SIZE));
		value.setHorizontalAlignment(JLabel.CENTER);
		final JPanel panel = new JPanel(new BorderLayout());
		panel.add(icon, BorderLayout.WEST);
		panel.add(value, BorderLayout.CENTER);
		panel.setOpaque(false);
		panel.setToolTipText(name);
		statsPanel.add(panel);
		return icon;
	}

	private static ImageIcon loadHeart(String path)
	{
		final BufferedImage image = ImageUtil.loadImageResource(AlternateSprites.class, path);
		return new ImageIcon(ImageUtil.resizeImage(image, STAT_ICON_SIZE, STAT_ICON_SIZE));
	}

	private void updateHeart()
	{
		if (player.getPoison() >= VENOM_THRESHOLD)
		{
			heartIcon.setFixedIcon(HEART_VENOM);
		}
		else if (player.getPoison() > 0)
		{
			heartIcon.setFixedIcon(HEART_POISON);
		}
		else if (player.getDisease() > 0)
		{
			heartIcon.setFixedIcon(HEART_DISEASE);
		}
		else
		{
			heartIcon.setSprite(SpriteID.Staticons.HITPOINTS);
		}
	}

	public void setWorldVisible(boolean visible)
	{
		worldLabel.setVisible(visible);
	}

	private void updateSpellbookIcon(int spellbook)
	{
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
		if (spellbookIcon.setSprite(spriteID))
		{
			spellbookIcon.setToolTipText(name);
		}
	}

	private class SpriteLabel extends JLabel
	{
		private final int size;
		private int requestedSprite = -1;

		private SpriteLabel(int size)
		{
			this.size = size;
		}

		private boolean setSprite(int spriteID)
		{
			if (requestedSprite == spriteID)
			{
				return false;
			}
			requestedSprite = spriteID;
			spriteManager.getSpriteAsync(spriteID, 0, image -> SwingUtilities.invokeLater(() ->
			{
				if (requestedSprite == spriteID)
				{
					setIcon(new ImageIcon(ImageUtil.resizeImage(image, size, size)));
				}
			}));
			return true;
		}

		private void setFixedIcon(ImageIcon image)
		{
			requestedSprite = -1;
			setIcon(image);
		}
	}
}
