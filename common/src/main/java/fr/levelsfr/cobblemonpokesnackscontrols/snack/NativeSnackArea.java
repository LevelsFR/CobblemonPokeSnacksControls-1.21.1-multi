package fr.levelsfr.cobblemonpokesnackscontrols.snack;

import net.minecraft.core.BlockPos;

public record NativeSnackArea(BlockPos center, int horizontalRadius, int verticalRadius) {
    public static final int NATIVE_POKE_SNACK_HORIZONTAL_RADIUS = 8;
    public static final int NATIVE_POKE_SNACK_VERTICAL_RADIUS = 8;

    public static NativeSnackArea forPokeSnack(BlockPos center) {
        return forPokeSnack(center, NATIVE_POKE_SNACK_HORIZONTAL_RADIUS, NATIVE_POKE_SNACK_VERTICAL_RADIUS);
    }

    public static NativeSnackArea forPokeSnack(BlockPos center, int horizontalRadius, int verticalRadius) {
        return new NativeSnackArea(
                center,
                horizontalRadius,
                verticalRadius
        );
    }

    public NativeSnackArea {
        center = center.immutable();
        horizontalRadius = Math.max(0, horizontalRadius);
        verticalRadius = Math.max(0, verticalRadius);
    }

    public boolean overlaps(NativeSnackArea other) {
        return overlaps(center, other.center, (long) horizontalRadius + other.horizontalRadius,
                (long) verticalRadius + other.verticalRadius);
    }

    static boolean pokeSnacksOverlap(BlockPos first, BlockPos second) {
        return overlaps(first, second, 2L * NATIVE_POKE_SNACK_HORIZONTAL_RADIUS,
                2L * NATIVE_POKE_SNACK_VERTICAL_RADIUS);
    }

    private static boolean overlaps(BlockPos first, BlockPos second, long horizontalDistance, long verticalDistance) {
        return Math.abs((long) first.getX() - second.getX()) <= horizontalDistance
                && Math.abs((long) first.getY() - second.getY()) <= verticalDistance
                && Math.abs((long) first.getZ() - second.getZ()) <= horizontalDistance;
    }
}
