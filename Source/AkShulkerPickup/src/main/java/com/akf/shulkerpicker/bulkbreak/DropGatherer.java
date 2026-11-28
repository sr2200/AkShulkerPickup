package com.akf.shulkerpicker.bulkbreak;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 一括破壊で出たアイテムと経験値オーブを覚えて、プレイヤーの足元へ移す（設計書 4.11.6）。
 * サーバーの1つのスレッドで続けて動くので、覚えている間に出たものはこの破壊のドロップと見なす。
 *
 * <p>起点ブロックのドロップは、Fabric API の AFTER より後（バニラの {@code playerDestroy}）で出る。そのため一括破壊を終えたあとも、
 * そのティックの終わりか次の一括破壊まで、<b>起点のブロックの中に出たもの</b>だけを見張って足元へ移す。
 */
public final class DropGatherer {
	private static ServerLevel level;
	private static final List<Entity> CAPTURED = new ArrayList<>();

	/** 起点のドロップの見張り。 */
	private static ServerLevel watchLevel;
	private static AABB watchBox;
	private static Player watchPlayer;
	private static boolean watchGather;

	private DropGatherer() {
	}

	public static void start(ServerLevel target) {
		stopWatching();
		CAPTURED.clear();
		level = target;
	}

	public static boolean active() {
		return level != null || watchLevel != null;
	}

	/** ServerEntityEvents.ENTITY_LOAD から呼ぶ。 */
	public static void onEntityLoad(Entity entity, ServerLevel world) {
		if (!(entity instanceof ItemEntity || entity instanceof ExperienceOrb)) {
			return;
		}
		if (level == world) {
			CAPTURED.add(entity);
		} else if (watchLevel == world && watchBox.contains(entity.position())) {
			if (watchGather) {
				moveToFeet(entity, watchPlayer);
			}
		}
	}

	/**
	 * 覚えるのをやめる。{@code gather} なら足元へ移す。そのあと、起点 {@code origin} の中に出るドロップを見張る。
	 */
	public static void finish(Player player, BlockPos origin, boolean gather) {
		ServerLevel captured = level;
		if (gather) {
			for (Entity entity : CAPTURED) {
				moveToFeet(entity, player);
			}
		}
		CAPTURED.clear();
		level = null;
		if (captured != null) {
			watchLevel = captured;
			watchBox = new AABB(origin).inflate(0.25);
			watchPlayer = player;
			watchGather = gather;
		}
	}

	private static void moveToFeet(Entity entity, Player player) {
		if (entity.isRemoved()) {
			return;
		}
		Vec3 feet = player.position();
		entity.snapTo(feet);
		entity.setDeltaMovement(Vec3.ZERO);
		if (entity instanceof ItemEntity item) {
			item.setNoPickUpDelay();
		}
	}

	/** 覚えたものを捨てる（破壊がキャンセルされたとき、ティックの終わり）。 */
	public static void cancel() {
		CAPTURED.clear();
		level = null;
		stopWatching();
	}

	private static void stopWatching() {
		watchLevel = null;
		watchBox = null;
		watchPlayer = null;
	}
}
