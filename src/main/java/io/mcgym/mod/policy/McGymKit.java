package io.mcgym.mod.policy;

/**
 * Supported MCGym PvP kits matching MCSim / MCGym-PPO presets.
 */
public enum McGymKit {
    SWORD(0, "sword", "Sword (MCTiers)", 44, new int[]{3, 3, 2, 2, 2, 2, 11, 7}, 0xFF38BDF8, "sword.mcgym"),
    AXE(1, "axe", "Axe & Shield", 76, new int[]{3, 3, 2, 2, 2, 2, 11, 7, 2, 4}, 0xFFF59E0B, "axe.mcgym"),
    DIAPOT(2, "diapot", "DiaPot (MCTiers)", 76, new int[]{3, 3, 2, 2, 2, 2, 11, 7, 2, 5}, 0xFFF43F5E, "diapot.mcgym"),
    MACE(3, "mace", "ElyMace (8B)", 108, new int[]{3, 3, 2, 2, 2, 2, 11, 7, 2, 8, 2}, 0xFFA855F7, "mace_8b.mcgym"),
    STUN_SHOWCASE(3, "stun_showcase", "Stun Showcase (FW3+WB2)", 108, new int[]{3, 3, 2, 2, 2, 2, 11, 7, 2, 8, 2}, 0xFF10B981, "stun_showcase.mcgym");

    public final int kitId;
    public final String id;
    public final String displayName;
    public final int obsDim;
    public final int[] nvec;
    public final int accentColor;
    public final String defaultModelFile;

    McGymKit(int kitId, String id, String displayName, int obsDim, int[] nvec, int accentColor, String defaultModelFile) {
        this.kitId = kitId;
        this.id = id;
        this.displayName = displayName;
        this.obsDim = obsDim;
        this.nvec = nvec;
        this.accentColor = accentColor;
        this.defaultModelFile = defaultModelFile;
    }

    public int logitDim() {
        int sum = 0;
        for (int n : nvec) sum += n;
        return sum;
    }

    public static McGymKit fromId(String s) {
        if (s == null) return SWORD;
        String low = s.toLowerCase();
        for (McGymKit k : values()) {
            if (k.id.equals(low) || k.name().equalsIgnoreCase(low)) return k;
        }
        return SWORD;
    }
}
