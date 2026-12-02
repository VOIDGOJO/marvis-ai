package marvis.hud;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Manual world->screen projection (first-person) so no world-render internals are needed. */
public class Projection {
    final double ex, ey, ez, rx, rz, fx, fy, fz, tanHalf, aspect;
    final int w, h;

    public Projection(Player p, float pt, int w, int h, double fovDeg) {
        Vec3 eye = p.getEyePosition(pt);
        ex = eye.x; ey = eye.y; ez = eye.z;
        double yaw = Math.toRadians(p.getViewYRot(pt)), pitch = Math.toRadians(p.getViewXRot(pt));
        fx = -Math.sin(yaw) * Math.cos(pitch); fy = -Math.sin(pitch); fz = Math.cos(yaw) * Math.cos(pitch);
        rx = -Math.cos(yaw); rz = -Math.sin(yaw);
        this.w = w; this.h = h; this.aspect = (double) w / h;
        this.tanHalf = Math.tan(Math.toRadians(fovDeg) / 2);
    }

    private double[] cam(double x, double y, double z) {
        double vx = x - ex, vy = y - ey, vz = z - ez;
        double cx = vx * rx + vz * rz;
        double cy = vx * (-rz * fy) + vy * (rz * fx - rx * fz) + vz * (rx * fy);
        double cz = vx * fx + vy * fy + vz * fz;
        return new double[]{cx, cy, cz};
    }

    /** Returns {x1,y1,x2,y2} screen rect of the box, or null if fully behind / off-screen. */
    public int[] box(AABB bb) {
        double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9; int front = 0;
        for (int i = 0; i < 8; i++) {
            double[] c = cam((i & 1) == 0 ? bb.minX : bb.maxX, (i & 2) == 0 ? bb.minY : bb.maxY, (i & 4) == 0 ? bb.minZ : bb.maxZ);
            if (c[2] > 0.05) front++;
            double z = Math.max(c[2], 0.05);
            double sx = ((c[0] / z) / (tanHalf * aspect) + 1) / 2 * w;
            double sy = (1 - (c[1] / z) / tanHalf) / 2 * h;
            minX = Math.min(minX, sx); maxX = Math.max(maxX, sx); minY = Math.min(minY, sy); maxY = Math.max(maxY, sy);
        }
        if (front == 0) return null;
        if (maxX < 0 || minX > w || maxY < 0 || minY > h) return null;
        return new int[]{(int) minX, (int) minY, (int) maxX, (int) maxY};
    }
}
