package hu.openig.mechanics;

import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import hu.openig.model.GroundwarWorld;
import hu.openig.model.Player;

public final class CustomSwitches {
    private CustomSwitches() { }

    public static boolean groundwarPlayerAI = false;

    public static boolean handleGroundwarKey(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_1 && e.isAltDown() && !e.isControlDown()) {
            groundwarPlayerAI = !groundwarPlayerAI;
            playToggleSound(groundwarPlayerAI);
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

    /** Külön szálon lejátszott visszajelző hang (ne akadjon meg a játék). */
    private static void playToggleSound(final boolean enabled) {
        new Thread(() -> {
            try {
                if (enabled) {
                    beep(880, 70);
                    Thread.sleep(40);
                    beep(1175, 90);
                } else {
                    beep(587, 70);
                    Thread.sleep(40);
                    beep(440, 110);
                }
            } catch (Exception ex) {
                Toolkit.getDefaultToolkit().beep();
            }
        }).start();
    }

    private static void beep(int hz, int msecs) throws Exception {
        float sampleRate = 44100f;
        byte[] buf = new byte[(int)(sampleRate * msecs / 1000)];
        for (int i = 0; i < buf.length; i++) {
            double angle = i / (sampleRate / hz) * 2.0 * Math.PI;
            buf[i] = (byte)(Math.sin(angle) * 60.0);
        }
        AudioFormat af = new AudioFormat(sampleRate, 8, 1, true, false);
        try (SourceDataLine sdl = AudioSystem.getSourceDataLine(af)) {
            sdl.open(af);
            sdl.start();
            sdl.write(buf, 0, buf.length);
            sdl.drain();
        }
    }
}
