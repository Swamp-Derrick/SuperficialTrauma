package com.swampd.superficialtrauma.common.config;

import com.swampd.superficialtrauma.SuperficialTrauma;
import com.swampd.superficialtrauma.common.damage.DamageKind;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.*;

/** Data-pack IDs, not the shared tacz:ammo / tacz:modern_kinetic_gun item IDs. */
public final class TaczConfig {
    public static final String FILE_NAME = "superficialtrauma-tacz-server.toml";
    public enum Category {
        LOW_VELOCITY(DamageKind.TACZ_LOW_VELOCITY), HIGH_VELOCITY(DamageKind.TACZ_HIGH_VELOCITY),
        SHOTGUN(DamageKind.TACZ_SHOTGUN), EXPLOSIVE(DamageKind.EXPLOSION), NONE(DamageKind.TACZ_UNCLASSIFIED);
        public final DamageKind kind;
        Category(DamageKind kind) { this.kind = kind; }
    }
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> AMMO_MAPPINGS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GUN_OVERRIDES;
    public static final ModConfigSpec.EnumValue<Category> UNKNOWN_AMMO;
    private static final ModConfigSpec.BooleanValue WARN;
    private static final Set<String> WARNED = new HashSet<>();
    static {
        var b = new ModConfigSpec.Builder();
        var defaults = new ArrayList<String>();
        for (String id : List.of("22wmr", "357mag", "45acp", "46x30", "500mag", "50ae", "57x28", "762x25", "9mm"))
            defaults.add("tacz:" + id + "=LOW_VELOCITY");
        for (String id : List.of("308", "30_06", "338", "45_70", "50bmg", "545x39", "556x45", "58x42", "68x51fury", "762x39", "762x54", "792x57"))
            defaults.add("tacz:" + id + "=HIGH_VELOCITY");
        defaults.addAll(List.of("tacz:12g=SHOTGUN", "tacz:40mm=EXPLOSIVE", "tacz:rpg_rocket=EXPLOSIVE"));
        AMMO_MAPPINGS = b.comment("TACZ ammo DATA IDs: namespace:id=LOW_VELOCITY, HIGH_VELOCITY, SHOTGUN, EXPLOSIVE or NONE.",
                "NONE disables ST impact wounds only; health damage and secondary explosions are unchanged.",
                "Explosive projectiles merge direct hit + immediate blast on the direct victim before downing.",
                "Last duplicate wins. Restart the server after editing. All 24 default r7 ammo IDs are listed.")
                .worldRestart().defineListAllowEmpty("ammoMappings", defaults, () -> "pack:ammo=LOW_VELOCITY", TaczConfig::validRule);
        GUN_OVERRIDES = b.comment("Optional gun DATA ID overrides; higher priority than ammo mappings (e.g. slug variants).")
                .worldRestart().defineListAllowEmpty("gunOverrides", List.<String>of(), () -> "pack:gun=HIGH_VELOCITY", TaczConfig::validRule);
        UNKNOWN_AMMO = b.comment("Fallback for unmapped third-party ammo.").worldRestart()
                .defineEnum("unknownAmmoCategory", Category.LOW_VELOCITY);
        WARN = b.comment("Log unmapped ammo and gun IDs once per ammo per server session (up to 1024 IDs).")
                .define("warnUnknownAmmo", true);
        SPEC = b.build();
    }
    private TaczConfig() { }
    public static boolean validRule(Object value) {
        if (!(value instanceof String rule)) return false;
        String[] parts = rule.split("=", -1);
        if (parts.length != 2 || !parts[0].trim().contains(":") || ResourceLocation.tryParse(parts[0].trim()) == null) return false;
        try { Category.valueOf(parts[1].trim()); return true; }
        catch (IllegalArgumentException ignored) { return false; }
    }
    public static Category resolve(String ammo, String gun, List<? extends String> ammoRules,
                                   List<? extends String> gunRules, Category fallback) {
        Category result = lookup(gun, gunRules);
        if (result == null) result = lookup(ammo, ammoRules);
        return result == null ? fallback : result;
    }
    private static Category lookup(String id, List<? extends String> rules) {
        for (int i = rules.size() - 1; i >= 0; i--) {
            String rule = rules.get(i);
            int separator = rule.indexOf('=');
            if (separator > 0 && rule.substring(0, separator).trim().equals(id) && validRule(rule))
                return Category.valueOf(rule.substring(separator + 1).trim());
        }
        return null;
    }
    public static Category classify(String ammo, String gun) {
        var ammoRules = SPEC.isLoaded() ? AMMO_MAPPINGS.get() : AMMO_MAPPINGS.getDefault();
        var gunRules = SPEC.isLoaded() ? GUN_OVERRIDES.get() : GUN_OVERRIDES.getDefault();
        Category fallback = SPEC.isLoaded() ? UNKNOWN_AMMO.get() : UNKNOWN_AMMO.getDefault();
        if (lookup(ammo, ammoRules) == null && lookup(gun, gunRules) == null
                && (!SPEC.isLoaded() || WARN.get()) && WARNED.size() < 1024 && WARNED.add(ammo)) {
            SuperficialTrauma.LOGGER.warn("Unmapped TACZ ammo '{}' (gun '{}'): using {}. Add '{}={}' to {} ammoMappings.",
                    ammo, gun, fallback, ammo, fallback, FILE_NAME);
        }
        return resolve(ammo, gun, ammoRules, gunRules, fallback);
    }
    public static void clearWarnings() { WARNED.clear(); }
}
