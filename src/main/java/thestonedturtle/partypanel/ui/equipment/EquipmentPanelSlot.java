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

import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ImageUtil;
import thestonedturtle.partypanel.ImgUtil;
import thestonedturtle.partypanel.data.GameItem;

public class EquipmentPanelSlot extends JLabel
{
	private static final int IMAGE_SIZE = 48; // Background is squared at 32x32, we want 50% bigger so 48x48
	private final BufferedImage background;
	private ImageIcon placeholder;
	private GameItem item;

	EquipmentPanelSlot(final BufferedImage background)
	{
		super();

		this.background = background;
		setVerticalAlignment(JLabel.CENTER);
		setHorizontalAlignment(JLabel.CENTER);
	}

	void setPlaceholder(final BufferedImage sprite)
	{
		placeholder = new ImageIcon(ImageUtil.resizeImage(ImgUtil.overlapImages(sprite, background, false), IMAGE_SIZE, IMAGE_SIZE));
		if (getIcon() == null)
		{
			setIcon(placeholder);
		}
	}

	void setGameItem(final GameItem item, final ItemManager itemManager)
	{
		if (Objects.equals(this.item, item))
		{
			return;
		}
		this.item = item;
		setIcon(placeholder);
		setToolTipText(item == null ? null : item.getDisplayName());
		if (item != null)
		{
			final AsyncBufferedImage image = itemManager.getImage(item.getId(), item.getQty(), item.isStackable());
			image.onLoaded(() -> SwingUtilities.invokeLater(() ->
			{
				if (this.item == item)
				{
					setIcon(new ImageIcon(ImageUtil.resizeImage(ImgUtil.overlapImages(image, background, true), IMAGE_SIZE, IMAGE_SIZE)));
				}
			}));
		}
	}
}
