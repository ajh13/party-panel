import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.swing.*;
import com.google.common.cache.Cache;
import net.runelite.api.*;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.*;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import net.runelite.client.util.AsyncBufferedImage;
import thestonedturtle.partypanel.data.*;
import thestonedturtle.partypanel.ui.equipment.*;

class EquipmentSmoke {
    static PlayerEquipmentPanel panel;
    static final PartyPlayer player = new PartyPlayer();
    static void edt(Runnable r) throws Exception { SwingUtilities.invokeAndWait(r); }
    static void check(boolean b,String msg) { if (!b) throw new AssertionError(msg); }
    static int listeners(AsyncBufferedImage img) throws Exception {
        Field f=AsyncBufferedImage.class.getDeclaredField("listeners"); f.setAccessible(true); return ((java.util.List)f.get(img)).size();
    }
    public static void main(String[] args) throws Exception {
        BufferedImage tile=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        ScheduledExecutorService ex=(ScheduledExecutorService)Proxy.newProxyInstance(EquipmentSmoke.class.getClassLoader(),new Class<?>[]{ScheduledExecutorService.class},(p,m,a)->null);
        ClientThread thread=new ClientThread(){ public void invoke(BooleanSupplier callback){} public void invokeLater(Runnable r){r.run();} };
        var c=ItemManager.class.getDeclaredConstructor(Client.class,ScheduledExecutorService.class,ClientThread.class,EventBus.class,ItemClient.class,RuneLiteConfig.class);
        c.setAccessible(true);
        ItemManager im=c.newInstance(null,ex,thread,new EventBus(),null,null);
        var sc=SpriteManager.class.getDeclaredConstructor(Client.class,ClientThread.class,InfoBoxManager.class); sc.setAccessible(true);
        SpriteManager sm=sc.newInstance(null,thread,null);
        Field cacheField=SpriteManager.class.getDeclaredField("cache"); cacheField.setAccessible(true);
        Cache<Long,BufferedImage> cache=(Cache<Long,BufferedImage>)cacheField.get(sm);
        for(Field f:SpriteID.class.getFields()){if(f.getName().startsWith("EQUIPMENT_SLOT_"))cache.put((long)f.getInt(null)<<32,tile);}
        edt(()->panel=new PlayerEquipmentPanel(player,sm,im)); edt(()->{}); edt(()->{});
        final int C=GridBagConstraints.CENTER, W=GridBagConstraints.WEST, E=GridBagConstraints.EAST;
        int[][] expected={{1,0,C,0,0},{2,0,W,0,0},{0,1,E,0,0},{1,1,C,0,0},{2,1,W,0,0},{0,2,C,0,15},{1,2,C,0,0},{2,2,C,15,0},{1,3,C,0,0},{0,4,C,0,15},{1,4,C,0,0},{2,4,C,15,0}};
        JLabel head=(JLabel)panel.getComponent(0), quiver=(JLabel)panel.getComponent(1);
        edt(()->{
            check(panel.getComponentCount()==12,"twelve slots");
            for(int i=0;i<expected.length;i++){
                JLabel slot=(JLabel)panel.getComponent(i);
                GridBagConstraints gc=((GridBagLayout)panel.getLayout()).getConstraints(slot);
                int[] actual={gc.gridx,gc.gridy,gc.anchor,slot.getInsets().left,slot.getInsets().right};
                check(Arrays.equals(expected[i],actual)&&gc.ipadx==4&&gc.ipady==3,"position/anchor/padding "+i);
                check(slot.getIcon()!=null,"placeholder "+i);
            }
            check(!quiver.isVisible(),"hidden quiver");
            player.getQuiver().setInInventory(true); panel.refresh(); check(quiver.isVisible(),"quiver visible unchanged ammo");
            player.getQuiver().setInInventory(false); panel.refresh(); check(!quiver.isVisible(),"quiver hidden unchanged ammo");
        });
        final Icon placeholder=head.getIcon();
        final GameItem a=new GameItem(1,1,"A",false),b=new GameItem(2,1,"B",false);
        edt(()->{player.setEquipment(new GameItem[]{a}); panel.refresh(); player.setEquipment(new GameItem[]{new GameItem(1,1,"A",false)}); panel.refresh();});
        final AsyncBufferedImage imageA=im.getImage(1,1,false);
        check(listeners(imageA)==1,"equal item must not enqueue duplicate image callback");
        edt(()->{player.setEquipment(new GameItem[]{b}); panel.refresh();});
        imageA.loaded(); edt(()->{check(head.getIcon()==placeholder,"late first item rejected");});
        final AsyncBufferedImage imageB=im.getImage(2,1,false);
        imageB.loaded(); edt(()->{check(head.getIcon()!=placeholder && "B".equals(head.getToolTipText()),"current item applied");});
        final Icon current=head.getIcon();
        Method setPlaceholder=EquipmentPanelSlot.class.getDeclaredMethod("setPlaceholder", BufferedImage.class); setPlaceholder.setAccessible(true);
        edt(()->{try {setPlaceholder.invoke(head,tile);}catch(Exception e){throw new AssertionError(e);} check(head.getIcon()==current,"late placeholder keeps item");});
        edt(()->{player.setEquipment(new GameItem[0]);panel.refresh();check(head.getIcon()!=current&&head.getToolTipText()==null,"clear worn item");});
        System.out.println("PASS: 12 slot positions, anchors, borders and insets; quiver visibility; equal-item callback suppression; late item and placeholder ordering; clear.");
    }
}
