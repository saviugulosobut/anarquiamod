package dev.anarchia.pvp;

import java.util.UUID;

/** Posicao observada e velocidade ESTIMADA do alvo (blocos por tick). */
public final class TargetTracker {
    // salto maior que isto em um tick e teleporte (perola, fruta do coro): a velocidade antiga nao vale
    static final double TELEPORT = 8;
    private UUID id;
    private double x, y, z, vx, vz;
    private long tick;
    private boolean known;

    public void reset() {
        id = null;
        known = false;
        vx = vz = 0;
    }

    public void observe(UUID target, double nx, double ny, double nz, long now) {
        long gap = now - tick;
        if (!target.equals(id) || gap < 1 || gap > 5) {
            known = false;
            vx = vz = 0;
        } else {
            double dx = (nx - x) / gap, dy = (ny - y) / gap, dz = (nz - z) / gap;
            if (Math.sqrt(dx * dx + dy * dy + dz * dz) > TELEPORT) {
                known = false;
                vx = vz = 0;
            } else {
                vx = known ? (vx + dx) / 2 : dx;
                vz = known ? (vz + dz) / 2 : dz;
                known = true;
            }
        }
        id = target;
        x = nx;
        y = ny;
        z = nz;
        tick = now;
    }

    public boolean velocityKnown() {
        return known;
    }

    public double predictedX(int ticks) {
        return x + vx * ticks;
    }

    public double predictedZ(int ticks) {
        return z + vz * ticks;
    }
}
