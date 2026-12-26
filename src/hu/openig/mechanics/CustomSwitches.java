package hu.openig.mechanics;

import java.awt.event.KeyEvent;
import hu.openig.model.GroundwarWorld;
import hu.openig.model.Player;

public final class CustomSwitches {
    private CustomSwitches() { }

    public static boolean groundwarPlayerAI = false;

    public static boolean handleGroundwarKey(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_1 && e.isAltDown() && !e.isControlDown()) {
            groundwarPlayerAI = !groundwarPlayerAI;
            e.consume();
            return true;
        }
        return false;
    }

    public static void runPlayerGroundwarAI(Player player, GroundwarWorld war) {
        if (groundwarPlayerAI && player != null && war != null) {
            AIGroundwar ai = new AIGroundwar(player, war);
            ai.run();
            ai.apply();
        }
    }
}
