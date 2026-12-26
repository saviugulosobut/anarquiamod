package dev.anarchia.pvp.movement;

/** Estima onde a perola vai cair (vanilla 1.21.1: arrasto 0.99 e gravidade 0.03 por tick). */
public final class PearlPredictor {
    public interface Solid {
        boolean at(double x, double y, double z);
    }

    private PearlPredictor() {}

    /** Ultimo ponto livre antes de bater {x, y, z}, ou null se nao bater em 200 ticks. */
    public static double[] landing(double x, double y, double z, double vx, double vy, double vz, Solid solid) {
        for (int tick = 0; tick < 200; tick++) {
            int steps = (int) Math.ceil(Math.sqrt(vx * vx + vy * vy + vz * vz) / 0.25) + 1;
            for (int i = 0; i < steps; i++) {
                double nx = x + vx / steps, ny = y + vy / steps, nz = z + vz / steps;
                if (solid.at(nx, ny, nz)) return new double[] {x, y, z};
                x = nx;
                y = ny;
                z = nz;
            }
            vx *= 0.99;
            vy = vy * 0.99 - 0.03;
            vz *= 0.99;
        }
        return null;
    }
}
