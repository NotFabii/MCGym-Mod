package io.mcgym.mod.policy;

/**
 * Decoded single-tick action emitted by an MCGym policy.
 */
public final class McGymAction {
    public static final int[] AXIS_VALS = {-1, 0, 1};
    public static final float[] YAW_BINS_DEG = {
        -40.0f, -20.0f, -10.0f, -4.0f, -1.5f, 0.0f, 1.5f, 4.0f, 10.0f, 20.0f, 40.0f
    };
    public static final float[] PITCH_BINS_DEG = {
        -20.0f, -8.0f, -2.5f, 0.0f, 2.5f, 8.0f, 20.0f
    };

    public int forward;      // -1 (S), 0, +1 (W)
    public int strafe;       // -1 (D), 0, +1 (A)
    public boolean jump;
    public boolean sprint;
    public boolean sneak;
    public boolean attack;
    public boolean useItem;
    public int itemSlot;     // 0..7
    public int offhandSlot;  // 0 = Shield, 1 = Totem
    public float deltaYaw;   // degrees/tick
    public float deltaPitch; // degrees/tick

    public static McGymAction fromIndices(int[] idx) {
        McGymAction a = new McGymAction();
        a.forward = AXIS_VALS[idx[0]];
        a.strafe = AXIS_VALS[idx[1]];
        a.jump = idx[2] != 0;
        a.sprint = idx[3] != 0;
        a.sneak = idx[4] != 0;
        a.attack = idx[5] != 0;
        a.deltaYaw = YAW_BINS_DEG[idx[6]];
        a.deltaPitch = PITCH_BINS_DEG[idx[7]];
        if (idx.length >= 10) {
            a.useItem = idx[8] != 0;
            a.itemSlot = idx[9];
        } else {
            a.useItem = false;
            a.itemSlot = 0;
        }
        a.offhandSlot = idx.length >= 11 ? idx[10] : 0;
        return a;
    }
}
