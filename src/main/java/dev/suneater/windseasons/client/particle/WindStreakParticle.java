package dev.suneater.windseasons.client.particle;

import dev.suneater.windseasons.client.ClientWindSeasonState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * Sleek thin translucent wind streak that glides with Overworld airflow and fades smoothly near terrain/shelter.
 */
public class WindStreakParticle extends SingleQuadParticle {
	private static final double[] WIND_TMP = new double[3];
	private final double flutterPhase;

	protected WindStreakParticle(
		ClientLevel level,
		double x, double y, double z,
		double xd, double yd, double zd,
		TextureAtlasSprite sprite
	) {
		super(level, x, y, z, xd, yd, zd, sprite);
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.gravity = 0.0f;
		this.friction = 1.0f;
		this.lifetime = 16 + this.random.nextInt(12);
		this.quadSize = 0.36f + this.random.nextFloat() * 0.24f;
		this.flutterPhase = this.random.nextDouble() * Math.PI * 2.0;
		this.setColor(0.95f, 0.98f, 1.0f);
		this.setAlpha(0.02f);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.removed) {
			return;
		}

		float lifeRatio = (float) this.age / (float) Math.max(1, this.lifetime);
		float envelope;
		if (lifeRatio < 0.25f) {
			envelope = lifeRatio / 0.25f;
		} else if (lifeRatio > 0.55f) {
			envelope = Math.max(0.0f, 1.0f - (lifeRatio - 0.55f) / 0.45f);
		} else {
			envelope = 1.0f;
		}
		this.setAlpha(0.36f * envelope);

		if (this.onGround || !ClientWindSeasonState.sampleClientParticleWind(this.level, this.x, this.y, this.z, WIND_TMP)) {
			// Rapidly fade out when hitting shelter or colliding with terrain/foliage
			this.age += 3;
			this.xd *= 0.7;
			this.zd *= 0.7;
			return;
		}

		double wx = WIND_TMP[0];
		double wz = WIND_TMP[1];
		double strength = WIND_TMP[2];
		double speedScale = 0.42 + 0.22 * strength;
		this.xd += (wx * speedScale - this.xd) * 0.35;
		this.zd += (wz * speedScale - this.zd) * 0.35;
		this.yd = Math.sin(this.age * 0.45 + this.flutterPhase) * 0.012;
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.TRANSLUCENT;
	}

	public static class Provider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet sprites;

		public Provider(SpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(
			SimpleParticleType type,
			ClientLevel level,
			double x, double y, double z,
			double xd, double yd, double zd,
			RandomSource random
		) {
			return new WindStreakParticle(level, x, y, z, xd, yd, zd, this.sprites.get(random));
		}
	}
}
