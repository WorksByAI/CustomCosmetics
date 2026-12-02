package com.customcosmetics.compatibility;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SwingAccessTest {
    public static class OldPlayer {
        public InteractionHand swingingArm = InteractionHand.OFF_HAND;
        public float getAttackAnim(float partial) { return .4f * partial; }
    }
    public record Animation(int duration) {}
    public static class OldItem { public Animation getSwingAnimation() { return new Animation(12); } }
    public static class ModernItem { public Animation getAttackAnimation() { return new Animation(15); } }
    public record Description(InteractionHand hand, Animation animation, int durationTicks) {}
    public static class ModernPlayer {
        public Description current = new Description(InteractionHand.OFF_HAND, new Animation(18), 6);
        public Description getCurrentSwing() { return current; }
        public float getSwingAnimation(float partial) { return .7f * partial; }
    }
    public static class OldRenderState { public HumanoidArm attackArm = HumanoidArm.LEFT; public float attackTime = .4f; }
    public static class ModernRenderState { public Description currentSwing; public float swingAnimation = .4f; }

    @Test void changesOnlyTheRenderHandAndKeepsTheSwingTiming() {
        var old = new OldRenderState();
        SwingAccess.replaceRenderHand(old, InteractionHand.MAIN_HAND, HumanoidArm.RIGHT);
        assertEquals(HumanoidArm.RIGHT, old.attackArm);
        SwingAccess.replaceRenderHand(old, InteractionHand.OFF_HAND, HumanoidArm.LEFT);
        assertEquals(HumanoidArm.RIGHT, old.attackArm);

        var player = new ModernPlayer();
        var render = new ModernRenderState();
        render.currentSwing = player.current;
        SwingAccess.replaceRenderHand(render, InteractionHand.MAIN_HAND, HumanoidArm.RIGHT);
        assertEquals(InteractionHand.OFF_HAND, player.current.hand());
        assertEquals(InteractionHand.MAIN_HAND, render.currentSwing.hand());
        assertSame(player.current.animation(), render.currentSwing.animation());
        assertEquals(player.current.durationTicks(), render.currentSwing.durationTicks());
    }
    @Test void bothSnapshotVersionsAreReadWithoutWritingOrStartingSwings() {
        var old = new OldPlayer(); var modern = new ModernPlayer();
        SwingAccess.validate(OldPlayer.class); SwingAccess.validate(ModernPlayer.class);
        assertFalse(SwingAccess.modern(old)); assertTrue(SwingAccess.modern(modern));
        assertEquals(.4f, SwingAccess.progress(old)); assertEquals(.7f, SwingAccess.progress(modern));
        assertEquals(InteractionHand.OFF_HAND, SwingAccess.hand(old)); assertEquals(InteractionHand.OFF_HAND, SwingAccess.hand(modern));
        assertEquals(InteractionHand.OFF_HAND, old.swingingArm); assertEquals(InteractionHand.OFF_HAND, modern.current.hand());
        old.swingingArm = null; assertEquals(InteractionHand.MAIN_HAND, SwingAccess.hand(old));
        modern.current = null; assertEquals(InteractionHand.MAIN_HAND, SwingAccess.hand(modern));
    }
    @Test void clearingAnInteractionSwingOnlyAffectsTheRenderSnapshot() {
        var old = new OldRenderState();
        SwingAccess.clearRenderSwing(old);
        assertEquals(0, old.attackTime);
        assertEquals(HumanoidArm.LEFT, old.attackArm);

        var player = new ModernPlayer();
        var render = new ModernRenderState();
        render.currentSwing = player.current;
        SwingAccess.clearRenderSwing(render);
        assertEquals(0, render.swingAnimation);
        assertNull(render.currentSwing);
        assertEquals(InteractionHand.OFF_HAND, player.current.hand());
    }
    @Test void baseDurationUsesItemTimingAndModernObservedInteractionAnimation() {
        var old = new OldPlayer(); var modern = new ModernPlayer();
        SwingAccess.validateItem(OldItem.class); SwingAccess.validateItem(ModernItem.class);
        assertEquals(12, SwingAccess.baseDuration(old, new OldItem()));
        assertEquals(18, SwingAccess.baseDuration(modern, new ModernItem()));
        modern.current = null; assertEquals(15, SwingAccess.baseDuration(modern, new ModernItem()));
    }
}
