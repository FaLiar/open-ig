package hu.openig.mechanics;

import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import hu.openig.model.Building;
import hu.openig.model.GroundwarObject;
import hu.openig.model.GroundwarUnit;
import hu.openig.model.GroundwarUnitType;
import hu.openig.model.GroundwarWorld;
import hu.openig.model.Location;
import hu.openig.model.Player;

public final class CustomSwitches {
    private CustomSwitches() { }

    /** Földi csata játékos AI irányítás kapcsolója (Alt + 1). */
    public static boolean groundwarPlayerAI = false;

    /** Billentyűkezelés (Alt + 1). */
    public static boolean handleGroundwarKey(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_1 && e.isAltDown() && !e.isControlDown()) {
            groundwarPlayerAI = !groundwarPlayerAI;
            playToggleSound(groundwarPlayerAI);
            e.consume();
            return true;
        }
        return false;
    }

    /** Okosított taktikai AI futtatása a játékos egységeire. */
    public static void runPlayerGroundwarAI(Player player, GroundwarWorld war) {
        if (!groundwarPlayerAI || player == null || war == null) {
            return;
        }

        List<GroundwarUnit> tanks = new ArrayList<>();
        List<GroundwarUnit> ranged = new ArrayList<>();
        List<GroundwarUnit> minelayers = new ArrayList<>();
        List<GroundwarUnit> paralizers = new ArrayList<>();

        List<GroundwarObject> enemyUnits = new ArrayList<>();
        List<GroundwarObject> enemyBuildings = new ArrayList<>();
        List<Building> friendlyRepairs = new ArrayList<>();

        for (GroundwarUnit u : war.units()) {
            if (u.isDestroyed()) {
                continue;
            }
            if (u.owner == player) {
                if (u.model.type == GroundwarUnitType.MINELAYER) {
                    minelayers.add(u);
                } else if (u.model.type == GroundwarUnitType.PARALIZER) {
                    paralizers.add(u);
                } else if (u.model.type == GroundwarUnitType.ARTILLERY
                        || u.model.type == GroundwarUnitType.ROCKET_SLED) {
                    ranged.add(u);
                } else {
                    tanks.add(u);
                }
            } else {
                enemyUnits.add(u);
            }
        }

        for (Building b : war.buildings()) {
            if (b.isDestroyed()) {
                continue;
            }
            if (b.owner == player) {
                if ("repair".equals(b.type.kind)) {
                    friendlyRepairs.add(b);
                }
            } else {
                if ("Defensive".equals(b.type.kind)
                        || ("Power".equals(b.type.kind) && b.isDamaged())
                        || "repair".equals(b.type.kind)) {
                    enemyBuildings.add(b);
                }
            }
        }

        if (enemyBuildings.isEmpty()) {
            for (Building b : war.buildings()) {
                if (!b.isDestroyed() && b.owner != player) {
                    enemyBuildings.add(b);
                }
            }
        }

        List<GroundwarObject> allTargets = new ArrayList<>();
        allTargets.addAll(enemyUnits);
        allTargets.addAll(enemyBuildings);

        if (allTargets.isEmpty()) {
            return;
        }

        Map<GroundwarObject, Integer> assignedCount = new HashMap<>();
        for (GroundwarUnit u : tanks) {
            if (u.attackTarget != null && !u.attackTarget.isDestroyed()) {
                assignedCount.merge(u.attackTarget, 1, Integer::sum);
            }
        }
        for (GroundwarUnit u : ranged) {
            if (u.attackTarget != null && !u.attackTarget.isDestroyed()) {
                assignedCount.merge(u.attackTarget, 1, Integer::sum);
            }
        }

        for (GroundwarUnit u : tanks) {
            if (!friendlyRepairs.isEmpty() && u.hp < u.model.hpMax * 0.35) {
                Building rep = findNearestBuilding(u, friendlyRepairs);
                if (rep != null && u.distance(rep) > 3.0) {
                    war.move(u, rep.location.x, rep.location.y);
                    continue;
                }
            }
            if (u.attackTarget != null && !u.attackTarget.isDestroyed()) {
                continue;
            }
            List<GroundwarObject> pool = !enemyUnits.isEmpty() ? enemyUnits : allTargets;
            GroundwarObject target = pickSmartTarget(u, pool, assignedCount, 4);
            if (target != null) {
                assignedCount.merge(target, 1, Integer::sum);
                war.attack(u, target);
            }
        }

        for (GroundwarUnit u : ranged) {
            GroundwarObject tooClose = findNearestObject(u, enemyUnits);
            if (tooClose != null && u.distance(tooClose) < 4.5) {
                int dx = u.location.x - tooClose.location.x;
                int dy = u.location.y - tooClose.location.y;
                int rx = u.location.x + Integer.signum(dx) * 4;
                int ry = u.location.y + Integer.signum(dy) * 4;
                if (war.canMove(u, rx, ry)) {
                    war.move(u, rx, ry);
                    continue;
                }
            }
            if (u.attackTarget != null && !u.attackTarget.isDestroyed()) {
                continue;
            }
            GroundwarObject target = pickSmartTarget(u, allTargets, assignedCount, 3);
            if (target != null) {
                assignedCount.merge(target, 1, Integer::sum);
                war.attack(u, target);
            }
        }

        for (GroundwarUnit u : paralizers) {
            if (u.attackTarget != null && !u.attackTarget.isDestroyed()) {
                continue;
            }
            if (!enemyUnits.isEmpty()) {
                GroundwarObject target = findNearestObject(u, enemyUnits);
                if (target != null) {
                    war.attack(u, target);
                }
            }
        }

        if (!minelayers.isEmpty()) {
            List<Location> unmined = new ArrayList<>();
            for (int y = 0; y < war.height(); y++) {
                for (int x = 0; x < war.width(); x++) {
                    if (war.isRoad(x, y) && !war.hasMine(x, y) && war.passable(x, y)) {
                        unmined.add(Location.of(x, y));
                    }
                }
            }
            for (GroundwarUnit u : minelayers) {
                if (war.isRoad(u.location.x, u.location.y) && !war.hasMine(u.location.x, u.location.y)) {
                    war.special(u);
                } else if (!u.isMoving() && !unmined.isEmpty()) {
                    Location best = Collections.min(unmined, Comparator.comparingDouble(
                            loc -> Math.hypot(u.location.x - loc.x, u.location.y - loc.y)));
                    war.move(u, best.x, best.y);
                }
            }
        }
    }

    private static GroundwarObject pickSmartTarget(
            final GroundwarUnit u,
            List<GroundwarObject> candidates,
            Map<GroundwarObject, Integer> assignedCount,
            int maxAttackersPerTarget) {
        if (candidates.isEmpty()) {
            return null;
        }
        List<GroundwarObject> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.comparingDouble(u::distance));
        for (GroundwarObject obj : sorted) {
            if (assignedCount.getOrDefault(obj, 0) < maxAttackersPerTarget) {
                return obj;
            }
        }
        return sorted.get(0);
    }

    private static GroundwarObject findNearestObject(GroundwarUnit u, List<GroundwarObject> list) {
        if (list.isEmpty()) {
            return null;
        }
        return Collections.min(list, Comparator.comparingDouble(u::distance));
    }

    private static Building findNearestBuilding(GroundwarUnit u, List<Building> list) {
        if (list.isEmpty()) {
            return null;
        }
        return Collections.min(list, Comparator.comparingDouble(u::distance));
    }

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
