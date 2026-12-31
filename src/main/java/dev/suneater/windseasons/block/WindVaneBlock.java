package dev.suneater.windseasons.block;

import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.wind.WindSimulation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.ExperimentalRedstoneUtils;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Redstone-emitting weather vane that aligns toward the wind direction and outputs signal 0..15.
 */
public class WindVaneBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty POWER = BlockStateProperties.POWER;
	private static final ThreadLocal<double[]> VANE_TMP = ThreadLocal.withInitial(() -> new double[3]);

	private static final VoxelShape SHAPE = Shapes.or(
		Block.box(5.0, 0.0, 5.0, 11.0, 2.0, 11.0),
		Block.box(6.5, 2.0, 6.5, 9.5, 15.0, 9.5)
	);

	public WindVaneBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
			.setValue(FACING, Direction.NORTH)
			.setValue(POWER, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction dir = context.getHorizontalDirection();
		return defaultBlockState().setValue(FACING, dir).setValue(POWER, 0);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && !oldState.is(this)) {
			updateFromWind(state, level, pos);
			level.scheduleTick(pos, this, 20);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		updateFromWind(state, level, pos);
		level.scheduleTick(pos, this, 20);
	}

	private void updateFromWind(BlockState state, Level level, BlockPos pos) {
		double[] vec = VANE_TMP.get();
		int power = 0;
		Direction facing = state.getValue(FACING);

		if (WindApi.sampleWind(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, vec)) {
			power = WindSimulation.toRedstonePower(vec[2]);
			if (vec[2] > 0.08) {
				facing = directionFromWind(vec[0], vec[1]);
			}
		}

		if (state.getValue(POWER) != power || state.getValue(FACING) != facing) {
			BlockState next = state.setValue(POWER, power).setValue(FACING, facing);
			level.setBlock(pos, next, 3);
			level.updateNeighborsAt(pos, this, ExperimentalRedstoneUtils.initialOrientation(level, null, null));
			level.updateNeighborsAt(pos.below(), this, ExperimentalRedstoneUtils.initialOrientation(level, Direction.DOWN, null));
		}
	}

	private static Direction directionFromWind(double wx, double wz) {
		if (Math.abs(wx) >= Math.abs(wz)) {
			return wx >= 0.0 ? Direction.EAST : Direction.WEST;
		}
		return wz >= 0.0 ? Direction.SOUTH : Direction.NORTH;
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int ownSignal(BlockState state, BlockGetter level, BlockPos pos) {
		return state.getValue(POWER);
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return state.getValue(POWER);
	}
}
