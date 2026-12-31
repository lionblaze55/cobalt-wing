package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;

/** Where the world is seen from: behind a ship, from its cockpit, or anywhere else. */
public final class Camera {
    public static final float DEFAULT_FOV = 58;

    private final Scene scene;
    /** The matrices the shaders use. The sky has one without the camera's place in it, since it is infinitely far. */
    public final float[] view = new float[16], proj = new float[16], vp = new float[16], skyVP = new float[16];

    private final float[] skyView = new float[16];
    /** Where it is and which way it looks. */
    public final V3 pos = new V3(), right = new V3(1, 0, 0), up = new V3(0, 1, 0), forward = new V3(0, 0, -1);

    final Quat rot = new Quat();
    /** How hard it shakes after an explosion or a hit. It dies away. */
    private float shake;

    /** The ship the player sits in or follows, and whether the view is from inside it. */
    int shipId = -1;

    boolean inside;
    /** Width by height of the screen, and the field of view from top to bottom in degrees. */
    private float aspect = 2, fovDeg = DEFAULT_FOV;
    /** For the cockpit, which is much closer than anything else, and the pilot's eye. */
    final float[] cockpitProj = new float[16];

    final V3 eye = new V3();

    Camera(Scene scene) {
        this.scene = scene;
    }

    public void setProjection(int wPx, int hPx) {
        aspect = wPx / (float) Math.max(1, hPx);
        scene.planets.pxW = wPx;
        scene.planets.pxH = hPx;
        setFov(fovDeg);
    }

    /** Vertical field of view in degrees. */
    public void setFov(float degrees) {
        fovDeg = degrees;
        float rad = (float) Math.toRadians(degrees);
        Gfx.perspective(proj, rad, aspect, 2f, 9000f);
        // A near plane far closer than the world's.
        Gfx.perspective(cockpitProj, rad, aspect, .04f, 40f);
    }

    public void snap(Ship s) {
        rot.set(s.rot);
    }

    /** Chase camera with a little lag. cockpit=true sits at the nose instead. */
    public void chase(Ship s, float dt, boolean cockpit) {
        shipId = s.id;
        inside = cockpit;
        scene.fxClock += dt;
        scene.frameDt = dt;
        rot.nlerp(s.rot, cockpit ? 1 : 1 - (float) Math.exp(-dt * 7));
        float roll = scene.rolls.phase(s.id);
        // From inside, a roll is a quick tilt and back.
        if (cockpit && roll >= 0) {
            rot.set(rot.mul(Quat.axis(0, 0, 1, -scene.rolls.dir(s.id) * .3f * (float) Math.sin(Math.PI * roll))));
        }
        forward.set(rot.forward());
        up.set(rot.up());
        right.set(rot.right());
        V3 p = cockpit
                ? s.pos.plus(s.rot.rot(0, .8f, -3))
                : s.pos.minus(forward.times(27)).plus(up.times(5.5f));
        eye.set(p);
        shake *= Math.exp(-dt * 7);
        if (shake > .02f) {
            p.addScaled(right, (scene.rng.nextFloat() - .5f) * shake * 3);
            p.addScaled(up, (scene.rng.nextFloat() - .5f) * shake * 3);
        }
        pos.set(p);
        update();
    }

    public void lookAt(V3 from, V3 target) {
        inside = false;
        pos.set(from);
        forward.set(target.minus(from).norm());
        right.set(forward.cross(new V3(0, 1, 0)).norm());
        up.set(right.cross(forward));
        update();
    }

    private void update() {
        Gfx.view(view, pos, right, up, forward);
        Gfx.mul(vp, proj, view);
        System.arraycopy(view, 0, skyView, 0, 16);
        skyView[12] = 0;
        skyView[13] = 0;
        skyView[14] = 0;
        Gfx.mul(skyVP, proj, skyView);
    }

    /** World point to normalized screen coordinates. Returns {sx 0..1, sy 0..1, depth}. depth<0 is behind. */
    public float[] project(V3 p) {
        float x = vp[0] * p.x + vp[4] * p.y + vp[8] * p.z + vp[12];
        float y = vp[1] * p.x + vp[5] * p.y + vp[9] * p.z + vp[13];
        float w = vp[3] * p.x + vp[7] * p.y + vp[11] * p.z + vp[15];
        if (Math.abs(w) < 1e-4f) {
            w = 1e-4f;
        }
        return new float[] {(x / w + 1) / 2, 1 - (y / w + 1) / 2, w};
    }

    public void addShake(float s) {
        shake = Math.min(1.5f, shake + s);
    }

    boolean visible(V3 p, float r) {
        float dx = p.x - pos.x,
                dy = p.y - pos.y,
                dz = p.z - pos.z,
                z = dx * forward.x + dy * forward.y + dz * forward.z;
        if (z < -r || dx * dx + dy * dy + dz * dz > 4000f * 4000f) {
            return false;
        }
        float x = dx * right.x + dy * right.y + dz * right.z;
        return x * x < (z + r * 2) * (z + r * 2) * 4f + r * r * 4;
    }
}
