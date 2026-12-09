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
package thestonedturtle.partypanel.data;

import lombok.Data;
import lombok.EqualsAndHashCode;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.messages.PartyData;
import thestonedturtle.partypanel.PartyPanelPlugin;

import java.util.Objects;

@Data
@EqualsAndHashCode
public class PartyPlayer
{
	private transient PartyMember member;
	private Stats stats;
	private GameItem[] inventory;
	private GameItem[] equipment;
	private Prayers prayers;
	private boolean staminaActive;
	private int poison;
	private int disease;
	private int world;
	private GameItem[] runesInPouch;
	private Quiver quiver;
	// 0=Standard, 1=Ancient, 2=Lunar, 3=Arceuus
	private int spellbook;

	public PartyPlayer()
	{
		this.member = null;
		this.stats = null;
		this.inventory = new GameItem[28];
		this.equipment = new GameItem[EquipmentInventorySlot.AMMO.getSlotIdx() + 1];
		this.prayers = null;
		this.staminaActive = false;
		this.poison = 0;
		this.disease = 0;
		this.world = 0;
		this.runesInPouch = new GameItem[0];
		this.quiver = new Quiver(null, false, false);
		this.spellbook = -1;
	}

	public PartyPlayer(final PartyMember member, final ItemManager itemManager)
	{
		this();

		updateMemberInfo(member, itemManager);
	}

	public PartyPlayer(final PartyMember member, final Client client, final ItemManager itemManager, final ClientThread clientThread)
	{
		this();
		this.staminaActive = client.getVarbitValue(VarbitID.STAMINA_DURATION) > 0;
		this.poison = client.getVarpValue(VarPlayerID.POISON);
		this.disease = client.getVarpValue(VarPlayerID.DISEASE);
		this.world = client.getWorld();

		if (member != null)
		{
			updateMemberInfo(member, itemManager);
		}

		clientThread.invoke(() -> updatePlayerInfo(client));
	}

	public void updatePlayerInfo(final Client client)
	{
		assert client.isClientThread();

		// Player is logged in
		if (client.getLocalPlayer() != null)
		{
			if (this.stats == null)
			{
				this.stats = new Stats(client);
			}

			if (this.prayers == null)
			{
				prayers = new Prayers(client);
			}
		}
	}

	public int getSkillBoostedLevel(final Skill skill)
	{
		if (stats == null)
		{
			return 0;
		}

		return stats.getBoostedLevels().get(skill);
	}

	public int getSkillRealLevel(final Skill skill)
	{
		return getSkillRealLevel(skill, false);
	}

	public int getSkillRealLevel(final Skill skill, final boolean allowVirtualLevels)
	{
		if (stats == null)
		{
			return 0;
		}

		return Math.min(stats.getBaseLevels().get(skill), allowVirtualLevels ? 126 : 99);
	}

	public void updateMemberInfo(final PartyMember newData, final ItemManager itemManager)
	{
		updateMemberInfo(newData, itemManager, null);
	}

	public void updateMemberInfo(final PartyMember newData, final ItemManager itemManager, final PartyData delta)
	{
		// The first delta may arrive after RuneLite has already populated other member fields.
		final boolean full = delta == null || member != newData || stats == null;
		member = newData;

		if ((full || delta.getInv() != null) && member.getInv() != null)
		{
			inventory = GameItem.convertItemsToGameItems(member.getInv(), itemManager);
			quiver.setInInventory(containsQuiver(inventory));
		}

		if ((full || delta.getWorn() != null) && member.getWorn() != null)
		{
			equipment = GameItem.convertItemsToGameItems(member.getWorn(), itemManager);
			quiver.setBeingWorn(containsQuiver(equipment));
		}

		if (prayers == null)
		{
			prayers = new Prayers();
		}

		if ((full || delta.getPrayers() != null) && member.getPrayers() != null)
		{
			prayers.updateFromPartyMember(member);
		}

		if (stats == null)
		{
			stats = new Stats();
		}
		if (full || delta.getStatBase() != null)
		{
			stats.updateBaseLevels(member);
		}
		if (full || delta.getStatBoost() != null)
		{
			stats.updateBoostedLevels(member);
		}
		if (full || delta.getSpecEnergy() != null)
		{
			stats.setSpecialPercent(member.getSpecEnergy());
		}
		if (full || delta.getRunEnergy() != null)
		{
			stats.setRunEnergy(member.getRunEnergy());
		}

		if ((full || delta.getRunePouch() != null) && member.getRunepouch() != null)
		{
			runesInPouch = GameItem.convertItemsToGameItems(member.getRunepouch(), itemManager);
		}

		if (full || delta.getQuiver() != null)
		{
			quiver.setQuiverAmmo(member.getQuiver() == null ? null : new GameItem(member.getQuiver(), itemManager));
		}
	}

	private static boolean containsQuiver(final GameItem[] items)
	{
		for (final GameItem item : items)
		{
			if (item != null && PartyPanelPlugin.DIZANAS_QUIVER_IDS.contains(item.getId()))
			{
				return true;
			}
		}
		return false;
	}

	public String getUsername()
	{
		final String username = member == null ? null : member.getDisplayName();

		if (Objects.equals(username, "<unknown>"))
		{
			return null;
		}

		return username;
	}
}
