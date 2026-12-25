package com.swampd.superficialtrauma.common.config;

import com.swampd.superficialtrauma.common.damage.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.swampd.superficialtrauma.common.config.TaczConfig.Category.*;

class TaczConfigTest {
    @Test void allBuiltInAmmoHasExplicitMapping() {
        var rules = TaczConfig.AMMO_MAPPINGS.getDefault();
        assertEquals(24, rules.size());
        assertTrue(rules.stream().allMatch(TaczConfig::validRule));
        assertEquals(LOW_VELOCITY, TaczConfig.resolve("tacz:9mm", "tacz:glock_17", rules, List.of(), NONE));
        assertEquals(HIGH_VELOCITY, TaczConfig.resolve("tacz:556x45", "tacz:m4a1", rules, List.of(), NONE));
        assertEquals(SHOTGUN, TaczConfig.resolve("tacz:12g", "tacz:m870", rules, List.of(), NONE));
        assertEquals(EXPLOSIVE, TaczConfig.resolve("tacz:rpg_rocket", "tacz:rpg7", rules, List.of(), LOW_VELOCITY));
        assertEquals(EXPLOSIVE, TaczConfig.resolve("tacz:40mm", "tacz:m320", rules, List.of(), LOW_VELOCITY));
        assertEquals(LOW_VELOCITY, TaczConfig.UNKNOWN_AMMO.getDefault());
    }
    @Test void thirdPartyOverridesAndLastDuplicateWin() {
        var rules = List.of("pack:ammo=LOW_VELOCITY", "pack:ammo=HIGH_VELOCITY");
        assertEquals(HIGH_VELOCITY, TaczConfig.resolve("pack:ammo", "pack:rifle", rules, List.of(), LOW_VELOCITY));
        assertEquals(NONE, TaczConfig.resolve("pack:ammo", "pack:rifle", rules, List.of("pack:rifle=NONE"), LOW_VELOCITY));
        assertEquals(LOW_VELOCITY, TaczConfig.resolve("new:round", "new:gun", rules, List.of(), LOW_VELOCITY));
    }
    @Test void rejectAmbiguousOrMalformedRules() {
        for (Object rule : List.of("ammo=LOW_VELOCITY", "Pack:ammo=LOW_VELOCITY", "pack:ammo=", "pack:ammo=typo", "pack:ammo=NONE=NONE", 1))
            assertFalse(TaczConfig.validRule(rule), rule.toString());
        assertTrue(TaczConfig.validRule(" pack:ammo = SHOTGUN "));
        assertTrue(TaczConfig.validRule("pack:rocket=EXPLOSIVE"));
    }
    @Test void newKindsRoundTripAndKeepOldKinds() {
        for (DamageKind kind : DamageKind.values()) assertEquals(kind, DamageKind.fromSerializedName(kind.serializedName()));
        assertTrue(DamageKind.TACZ_SHOTGUN.isShotgun());
        assertTrue(DamageKind.TACZ_HIGH_VELOCITY.isBullet());
        assertEquals(ArmorPenetration.bulletWound(DamageKind.CGM_HIGH_VELOCITY), ArmorPenetration.bulletWound(DamageKind.TACZ_HIGH_VELOCITY));
        assertNull(ArmorPenetration.bulletWound(DamageKind.TACZ_UNCLASSIFIED));
    }
}
