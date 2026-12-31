package dev.blockphone.ui;

import dev.blockphone.Phone;
import dev.blockphone.app.Apps;
import dev.blockphone.app.PhoneApp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** The circle menu opened with F. */
public class RadialScreen extends Screen {
    public record Action(String label, ItemStack icon, boolean stayOpen, Runnable run) {
        public static Action of(String label, Item icon, Runnable run) {
            return new Action(label, new ItemStack(icon), false, run);
        }

        /** For things you press several times in a row, like scrolling. */
        public static Action repeat(String label, Item icon, Runnable run) {
            return new Action(label, new ItemStack(icon), true, run);
        }
    }

    private static final int BUBBLE = 21;
    private final List<Action> actions;

    public RadialScreen(String title, List<Action> actions) {
        super(Component.literal(title));
        this.actions = actions;
    }

    public static RadialScreen main(Minecraft mc) {
        if (Phone.holding() == Phone.Holding.AWAY) {
            return new RadialScreen("", List.of(Action.of("Get phone", Items.IRON_INGOT, () -> Phone.get(mc))));
        }
        PhoneApp app = Phone.app();
        List<Action> list = new ArrayList<>();
        list.add(new Action(app.name() + " controls", app.icon(), false,
                () -> mc.setScreen(new RadialScreen(app.name(), app.controls(mc)))));
        list.add(Action.of("Fullscreen", Items.ITEM_FRAME, () -> Phone.open(mc)));
        list.add(Action.of("Apps", Items.CHEST, () -> mc.setScreen(apps(mc))));
        list.add(Action.of("Other hand", Items.STICK, () -> Phone.switchHand(mc)));
        list.add(Action.of(Phone.portrait() ? "Turn sideways" : "Turn upright", Items.REPEATER, () -> Phone.rotate(mc)));
        list.add(Action.of(Phone.headphones() ? "Headphones off" : "Headphones on", Items.JUKEBOX, () -> Phone.toggleHeadphones(mc)));
        list.add(Action.of("Put away", Items.BARRIER, () -> Phone.putAway(mc)));
        return new RadialScreen("Phone", list);
    }

    private static RadialScreen apps(Minecraft mc) {
        List<Action> list = new ArrayList<>();
        for (PhoneApp app : Apps.ALL) {
            list.add(new Action(app.name(), app.icon(), false, () -> Phone.select(app)));
        }
        return new RadialScreen("Apps", list);
    }

    /** Runs the button with this name, as if it were clicked. */
    public void choose(String label) {
        for (Action action : actions) {
            if (action.label().equals(label)) {
                run(action);
                return;
            }
        }
        throw new IllegalStateException("No button called " + label);
    }

    private void run(Action action) {
        action.run().run();
        if (!action.stayOpen() && minecraft.screen == this) onClose();
    }

    private int radius() {
        return actions.size() == 1 ? 0 : Math.max(52, Math.min(88, height / 2 - 40));
    }

    private int[] spot(int index) {
        double angle = -Math.PI / 2 + index * 2 * Math.PI / actions.size();
        return new int[] {
                width / 2 + (int) Math.round(Math.cos(angle) * radius()),
                height / 2 + (int) Math.round(Math.sin(angle) * radius())
        };
    }

    /** The button the mouse points towards, or -1. */
    private int hovered(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        double away = Math.sqrt(dx * dx + dy * dy);
        if (actions.size() == 1) return away <= BUBBLE + 8 ? 0 : -1;
        if (away < 22 || away > radius() + 50) return -1;
        double turn = (Math.atan2(dy, dx) + Math.PI / 2) / (2 * Math.PI);
        return Math.floorMod(Math.round((float) (turn * actions.size())), actions.size());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int hover = hovered(mouseX, mouseY);
        circle(graphics, width / 2, height / 2, radius() + BUBBLE + 10, 0x70000000);
        for (int i = 0; i < actions.size(); i++) {
            int[] at = spot(i);
            circle(graphics, at[0], at[1], i == hover ? BUBBLE + 3 : BUBBLE, i == hover ? 0xF03C7DD9 : 0xE0222228);
            graphics.renderItem(actions.get(i).icon(), at[0] - 8, at[1] - 8);
        }
        if (actions.size() == 1) {
            graphics.drawCenteredString(font, actions.get(0).label(), width / 2, height / 2 + BUBBLE + 14, 0xFFFFFFFF);
        } else {
            String text = hover >= 0 ? actions.get(hover).label() : getTitle().getString();
            graphics.drawCenteredString(font, text, width / 2, height / 2 - 4, 0xFFFFFFFF);
        }
    }

    private static void circle(GuiGraphics graphics, int x, int y, int r, int color) {
        for (int row = -r; row <= r; row++) {
            int half = (int) Math.sqrt(r * r - row * row);
            graphics.fill(x - half, y + row, x + half + 1, y + row + 1, color);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the world sharp behind the menu.
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int index = hovered(event.x(), event.y());
        if (index >= 0) run(actions.get(index));
        else onClose();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (minecraft.options.keySwapOffhand.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
