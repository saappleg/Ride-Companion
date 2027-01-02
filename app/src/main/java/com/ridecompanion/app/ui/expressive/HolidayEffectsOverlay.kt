package com.ridecompanion.app.ui.expressive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ridecompanion.app.HolidayEffect
import com.ridecompanion.app.HolidayTap
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private val GreetingSurface = Color(0xFF123D38)
private val GreetingAccent = Color(0xFFE6C26E)
private val GreetingText = Color(0xFFFFF3D0)
private val HintSurface = Color(0xFF163D31)
private val HintText = Color(0xFFFFF7E6)
private val EvergreenDeep = Color(0xFF1F6B4B)
private val EvergreenMid = Color(0xFF297A56)
private val EvergreenLight = Color(0xFF348D63)
private val EvergreenBrightDeep = Color(0xFF237454)
private val EvergreenBrightMid = Color(0xFF2E8A62)
private val EvergreenBrightLight = Color(0xFF3FA073)
private val TrunkBrown = Color(0xFF6F4A2F)
private val OrnamentGold = Color(0xFFF2C14E)
private val OrnamentRed = Color(0xFFD9534F)
private val OrnamentCream = Color(0xFFFFF4DA)
private val SnowFill = Color(0xFFF9FCFF)
private val SnowEdge = Color(0xFF6D9BBA)
private val DarkUnderlay = Color(0xFF16261E)
private val FireworkWhite = Color(0xFFFFFFFF)
private val NewYearColors = listOf(
    Color(0xFFFFC857),
    Color(0xFFFFF1CC),
    Color(0xFF46C7B8),
    Color(0xFFF59E42),
)
private val IndependenceColors = listOf(
    Color(0xFFD7263D),
    Color(0xFFFFFFFF),
    Color(0xFF1B54C8),
)
private val HeartLightColors = listOf(
    Color(0xFFC2476A),
    Color(0xFFA63A5E),
    Color(0xFFDE7A94),
)
private val HeartNightColors = listOf(
    Color(0xFFFF8FAA),
    Color(0xFFFFA9BE),
    Color(0xFFE77392),
)
private val CloverLightColors = listOf(
    Color(0xFF2E8B57),
    Color(0xFF3C9E67),
    Color(0xFF5BAE79),
)
private val CloverNightColors = listOf(
    Color(0xFF62C98F),
    Color(0xFF7BD7A2),
    Color(0xFF95DFB4),
)
private val CloverStem = Color(0xFF226B43)
private val CloverStemNight = Color(0xFF3E9566)
private val SparkleGold = Color(0xFFD9A93A)
private val SparkleGoldNight = Color(0xFFFFD86B)
private val SpringLeafLightColors = listOf(
    Color(0xFF3E8E5A),
    Color(0xFF5FAF6E),
    Color(0xFF7FBF7A),
    Color(0xFF4E9B63),
)
private val SpringLeafNightColors = listOf(
    Color(0xFF70C78D),
    Color(0xFF8AD8A0),
    Color(0xFFA1DE9E),
    Color(0xFF7AC998),
)
private val AutumnLeafLightColors = listOf(
    Color(0xFFB5522F),
    Color(0xFFC9852F),
    Color(0xFF7D8F3A),
    Color(0xFF9E3F35),
)
private val AutumnLeafNightColors = listOf(
    Color(0xFFE08A62),
    Color(0xFFEAB068),
    Color(0xFFADBC70),
    Color(0xFFD67A6D),
)
private val BatLightColor = Color(0xFF3D3049)
private val BatNightColor = Color(0xFFE1D0F0)
private val PumpkinOrange = Color(0xFFD97B2F)
private val PumpkinOrangeNight = Color(0xFFF09B4A)
private val PumpkinRib = Color(0xFF9E4F1C)
private val PumpkinRibNight = Color(0xFFB8682E)
private val PumpkinStem = Color(0xFF5E7A3A)
private val LeafVein = Color(0xFF28351F)
private const val TWO_PI = 6.2831855f
private const val MAX_SPARKS = 340
private const val MAX_SNOW_BURST = 140
private const val MAX_DRIFT_AMBIENT = 44
private const val MAX_DRIFT_BURST = 96

private enum class HolidayFamily {
    CHRISTMAS,
    FIREWORKS,
    DRIFT,
}

private val HolidayEffect.family: HolidayFamily
    get() = when (this) {
        HolidayEffect.CHRISTMAS -> HolidayFamily.CHRISTMAS
        HolidayEffect.NEW_YEAR, HolidayEffect.INDEPENDENCE_DAY -> HolidayFamily.FIREWORKS
        HolidayEffect.VALENTINES_DAY,
        HolidayEffect.ST_PATRICKS_DAY,
        HolidayEffect.EARTH_DAY,
        HolidayEffect.HALLOWEEN,
        HolidayEffect.THANKSGIVING,
        -> HolidayFamily.DRIFT
    }

/**
 * Decorative holiday layer for the passenger tablet.
 *
 * The canvas has no semantics and does not consume touches. Activity forwards taps from
 * dispatchTouchEvent, so passengers can trigger particles without blocking anything
 * underneath. The Clear effect button is the only pointer target and dismisses the overlay
 * for the rest of the local date. [tap] should carry a new [HolidayTap.id] for each gesture.
 */
@Composable
fun HolidayEffectsOverlay(
    effect: HolidayEffect,
    greeting: String?,
    hint: String,
    tap: HolidayTap?,
    isNightMode: Boolean,
    dismissLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val frameNanos = remember { mutableLongStateOf(0L) }
    val aspectRatio = remember { mutableFloatStateOf(16f / 10f) }
    val simulation = remember(effect) { HolidaySimulation(effect) }
    val latestTap = rememberUpdatedState(tap)
    val lastTapId = remember { mutableLongStateOf(-1L) }

    LaunchedEffect(effect) {
        simulation.reset()
        var previousNanos = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (previousNanos == 0L) previousNanos = now
                val dt = ((now - previousNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                previousNanos = now
                simulation.setAspect(aspectRatio.floatValue)
                val currentTap = latestTap.value
                if (currentTap != null && currentTap.id != lastTapId.longValue) {
                    lastTapId.longValue = currentTap.id
                    simulation.onTap(currentTap)
                }
                simulation.update(dt)
                frameNanos.longValue = now
            }
        }
    }

    val hintAlpha = remember(effect, hint) { mutableFloatStateOf(1f) }
    LaunchedEffect(effect, hint) {
        hintAlpha.floatValue = 1f
        if (hint.isBlank()) {
            hintAlpha.floatValue = 0f
            return@LaunchedEffect
        }
        delay(8_000L)
        val steps = 12
        for (step in 1..steps) {
            delay(40L)
            hintAlpha.floatValue = 1f - step / steps.toFloat()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.width > 0 && size.height > 0) {
                    aspectRatio.floatValue = size.width.toFloat() / size.height.toFloat()
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            with(simulation) {
                render(frameNanos.longValue, isNightMode)
            }
        }

        if (effect == HolidayEffect.NEW_YEAR) {
            val greetingText = greeting?.takeIf(String::isNotBlank) ?: "Happy New Year"
            val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val availableWidth = (maxWidth.value - 88f).coerceAtLeast(200f)
            val fittedSize = (availableWidth * 0.94f / (greetingText.length.coerceAtLeast(10) * 0.60f)) / fontScale
            val fontSize = fittedSize.coerceIn(20f, 92f)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = (maxHeight * 0.10f).coerceIn(64.dp, 72.dp),
                        start = 20.dp,
                        end = 20.dp,
                    )
                    .background(GreetingSurface, MaterialTheme.shapes.medium)
                    .border(1.dp, GreetingAccent.copy(alpha = 0.55f), MaterialTheme.shapes.medium)
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(
                    text = greetingText,
                    color = GreetingText,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.12f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 16.dp)
                .heightIn(min = 48.dp)
                .background(GreetingSurface, MaterialTheme.shapes.small)
                .border(1.dp, GreetingAccent.copy(alpha = 0.7f), MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClick = onDismiss)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = dismissLabel,
                color = GreetingText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }

        if (hint.isNotBlank() && hintAlpha.floatValue > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .alpha(hintAlpha.floatValue)
                    .background(HintSurface, MaterialTheme.shapes.small)
                    .border(1.dp, GreetingText.copy(alpha = 0.28f), MaterialTheme.shapes.small)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = hint,
                    color = HintText,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private data class Snowflake(
    var x: Float,
    var y: Float,
    val speed: Float,
    val drift: Float,
    val phase: Float,
    val radiusDp: Float,
    val alpha: Float,
)

private data class SnowBurstFlake(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var age: Float,
    val life: Float,
    val radiusDp: Float,
    val phase: Float,
)

private data class Rocket(
    var x: Float,
    var y: Float,
    val startX: Float,
    val startY: Float,
    val targetX: Float,
    val targetY: Float,
    var age: Float,
    val duration: Float,
    val color: Color,
)

private data class Spark(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var age: Float,
    val life: Float,
    val color: Color,
    val radiusDp: Float,
)

private data class DriftParticle(
    var x: Float,
    var y: Float,
    val speed: Float,
    val drift: Float,
    val phase: Float,
    val sizeDp: Float,
    var rotation: Float,
    val spin: Float,
    val alpha: Float,
    val tone: Int,
)

private data class DriftBurstParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var age: Float,
    val life: Float,
    val sizeDp: Float,
    var rotation: Float,
    val spin: Float,
    val tone: Int,
)

private class HolidaySimulation(private val effect: HolidayEffect) {
    private val random = Random(effect.ordinal * 7919 + 2027)
    private val snowflakes = ArrayList<Snowflake>(72)
    private val snowBursts = ArrayList<SnowBurstFlake>(MAX_SNOW_BURST)
    private val rockets = ArrayList<Rocket>(4)
    private val sparks = ArrayList<Spark>(MAX_SPARKS)
    private val drift = ArrayList<DriftParticle>(MAX_DRIFT_AMBIENT)
    private val driftBursts = ArrayList<DriftBurstParticle>(MAX_DRIFT_BURST)
    private var elapsed = 0f
    private var aspect = 1.6f
    private var nextAutoLaunch = 0.15f

    fun reset() {
        snowflakes.clear()
        snowBursts.clear()
        rockets.clear()
        sparks.clear()
        drift.clear()
        driftBursts.clear()
        elapsed = 0f
        nextAutoLaunch = 0.15f
        if (effect == HolidayEffect.CHRISTMAS) {
            repeat(72) {
                snowflakes += Snowflake(
                    x = random.nextFloat(),
                    y = random.nextFloat(),
                    speed = 0.028f + random.nextFloat() * 0.045f,
                    drift = 0.02f + random.nextFloat() * 0.04f,
                    phase = random.nextFloat() * TWO_PI,
                    radiusDp = 1.1f + random.nextFloat() * 1.4f,
                    alpha = 0.58f + random.nextFloat() * 0.38f,
                )
            }
        } else if (effect.family == HolidayFamily.DRIFT) {
            initDrift()
        }
    }

    private fun initDrift() {
        when (effect) {
            HolidayEffect.VALENTINES_DAY -> repeat(26) {
                drift += DriftParticle(
                    x = random.nextFloat(),
                    y = random.nextFloat(),
                    speed = 0.018f + random.nextFloat() * 0.034f,
                    drift = 0.016f + random.nextFloat() * 0.032f,
                    phase = random.nextFloat() * TWO_PI,
                    sizeDp = 6.5f + random.nextFloat() * 7.5f,
                    rotation = random.nextFloat() * 36f - 18f,
                    spin = 0f,
                    alpha = 0.60f + random.nextFloat() * 0.32f,
                    tone = random.nextInt(3),
                )
            }
            HolidayEffect.ST_PATRICKS_DAY -> {
                repeat(24) {
                    drift += DriftParticle(
                        x = random.nextFloat(),
                        y = random.nextFloat(),
                        speed = 0.018f + random.nextFloat() * 0.032f,
                        drift = 0.014f + random.nextFloat() * 0.028f,
                        phase = random.nextFloat() * TWO_PI,
                        sizeDp = 6.5f + random.nextFloat() * 7f,
                        rotation = random.nextFloat() * 360f,
                        spin = random.nextFloat() * 28f - 14f,
                        alpha = 0.60f + random.nextFloat() * 0.30f,
                        tone = random.nextInt(3),
                    )
                }
                repeat(12) {
                    drift += DriftParticle(
                        x = random.nextFloat(),
                        y = random.nextFloat(),
                        speed = 0.012f + random.nextFloat() * 0.020f,
                        drift = 0.010f + random.nextFloat() * 0.016f,
                        phase = random.nextFloat() * TWO_PI,
                        sizeDp = 2.4f + random.nextFloat() * 2.2f,
                        rotation = random.nextFloat() * 30f - 15f,
                        spin = 0f,
                        alpha = 0.55f + random.nextFloat() * 0.35f,
                        tone = 3,
                    )
                }
            }
            HolidayEffect.EARTH_DAY -> repeat(24) {
                drift += DriftParticle(
                    x = random.nextFloat(),
                    y = random.nextFloat(),
                    speed = 0.018f + random.nextFloat() * 0.034f,
                    drift = 0.022f + random.nextFloat() * 0.034f,
                    phase = random.nextFloat() * TWO_PI,
                    sizeDp = 7f + random.nextFloat() * 7f,
                    rotation = random.nextFloat() * 360f,
                    spin = random.nextFloat() * 36f - 18f,
                    alpha = 0.58f + random.nextFloat() * 0.32f,
                    tone = random.nextInt(4),
                )
            }
            HolidayEffect.HALLOWEEN -> repeat(12) {
                drift += DriftParticle(
                    x = random.nextFloat(),
                    y = random.nextFloat(),
                    speed = 0.018f + random.nextFloat() * 0.028f,
                    drift = 0.040f + random.nextFloat() * 0.055f,
                    phase = random.nextFloat() * TWO_PI,
                    sizeDp = 8f + random.nextFloat() * 7f,
                    rotation = random.nextFloat() * 24f - 12f,
                    spin = 0f,
                    alpha = 0.68f + random.nextFloat() * 0.26f,
                    tone = random.nextInt(2),
                )
            }
            HolidayEffect.THANKSGIVING -> repeat(26) {
                drift += DriftParticle(
                    x = random.nextFloat(),
                    y = random.nextFloat(),
                    speed = 0.020f + random.nextFloat() * 0.034f,
                    drift = 0.024f + random.nextFloat() * 0.036f,
                    phase = random.nextFloat() * TWO_PI,
                    sizeDp = 7f + random.nextFloat() * 7f,
                    rotation = random.nextFloat() * 360f,
                    spin = random.nextFloat() * 34f - 17f,
                    alpha = 0.60f + random.nextFloat() * 0.32f,
                    tone = random.nextInt(4),
                )
            }
            else -> Unit
        }
        while (drift.size > MAX_DRIFT_AMBIENT) drift.removeAt(drift.size - 1)
    }

    fun setAspect(value: Float) {
        if (value.isFinite() && value > 0.2f) aspect = value.coerceIn(0.5f, 4f)
    }

    fun onTap(tap: HolidayTap) {
        val x = tap.xFraction.coerceIn(0f, 1f)
        val y = tap.yFraction.coerceIn(0f, 1f)
        when (effect.family) {
            HolidayFamily.CHRISTMAS -> spawnSnowBurst(x, y)
            HolidayFamily.FIREWORKS -> spawnBurst(
                cx = x.coerceIn(0.10f, 0.90f),
                cy = y.coerceIn(0.12f, 0.58f),
                primary = null,
                scale = 1.05f,
            )
            HolidayFamily.DRIFT -> spawnDriftBurst(x, y)
        }
    }

    fun update(dt: Float) {
        if (dt <= 0f) return
        elapsed += dt
        when (effect.family) {
            HolidayFamily.CHRISTMAS -> updateSnow(dt)
            HolidayFamily.FIREWORKS -> updateFireworks(dt)
            HolidayFamily.DRIFT -> updateDrift(dt)
        }
    }

    private fun updateDrift(dt: Float) {
        for (particle in drift) {
            val sway = sin(elapsed * (0.72f + particle.speed * 7f) + particle.phase)
            particle.y += particle.speed * dt
            particle.x += sway * particle.drift * dt / aspect
            particle.rotation += particle.spin * dt
            if (particle.y > 1.05f) {
                particle.y = -0.05f
                particle.x = random.nextFloat()
            }
            if (particle.x < -0.05f) particle.x += 1.10f
            if (particle.x > 1.05f) particle.x -= 1.10f
        }
        val drag = exp(-2.35f * dt)
        val iterator = driftBursts.iterator()
        while (iterator.hasNext()) {
            val burst = iterator.next()
            burst.age += dt
            if (burst.age >= burst.life || burst.y > 1.08f) {
                iterator.remove()
                continue
            }
            burst.vx *= drag
            burst.vy = burst.vy * drag + 0.06f * dt
            burst.x += burst.vx * dt / aspect
            burst.y += burst.vy * dt
            burst.rotation += burst.spin * dt
        }
    }

    private fun spawnDriftBurst(x: Float, y: Float) {
        val count = when (effect) {
            HolidayEffect.VALENTINES_DAY -> 20
            HolidayEffect.ST_PATRICKS_DAY -> 19
            HolidayEffect.EARTH_DAY -> 22
            HolidayEffect.HALLOWEEN -> 14
            HolidayEffect.THANKSGIVING -> 22
            else -> 18
        }
        repeat(count) {
            val angle = random.nextFloat() * TWO_PI
            val speed = 0.12f + random.nextFloat() * 0.23f
            val spins = effect == HolidayEffect.EARTH_DAY ||
                effect == HolidayEffect.THANKSGIVING ||
                effect == HolidayEffect.ST_PATRICKS_DAY
            val sizeRange = when (effect) {
                HolidayEffect.VALENTINES_DAY -> 6f..13f
                HolidayEffect.ST_PATRICKS_DAY -> 7f..13f
                HolidayEffect.EARTH_DAY -> 7f..13f
                HolidayEffect.HALLOWEEN -> 8f..15f
                HolidayEffect.THANKSGIVING -> 7f..13f
                else -> 7f..13f
            }
            val rotationRange = when (effect) {
                HolidayEffect.VALENTINES_DAY -> -24f..24f
                HolidayEffect.HALLOWEEN -> -18f..18f
                else -> 0f..360f
            }
            driftBursts += DriftBurstParticle(
                x = x,
                y = y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 0.10f,
                age = 0f,
                life = 1.05f + random.nextFloat() * 0.85f,
                sizeDp = sizeRange.start + random.nextFloat() * (sizeRange.endInclusive - sizeRange.start),
                rotation = rotationRange.start + random.nextFloat() * (rotationRange.endInclusive - rotationRange.start),
                spin = if (spins) random.nextFloat() * 70f - 35f else 0f,
                tone = when (effect) {
                    HolidayEffect.HALLOWEEN -> random.nextInt(2)
                    HolidayEffect.VALENTINES_DAY -> random.nextInt(3)
                    HolidayEffect.ST_PATRICKS_DAY -> random.nextInt(3)
                    else -> random.nextInt(4)
                },
            )
        }
        if (effect == HolidayEffect.ST_PATRICKS_DAY) {
            repeat(5) {
                val angle = random.nextFloat() * TWO_PI
                val speed = 0.10f + random.nextFloat() * 0.16f
                driftBursts += DriftBurstParticle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 0.08f,
                    age = 0f,
                    life = 0.65f + random.nextFloat() * 0.45f,
                    sizeDp = 2.4f + random.nextFloat() * 2.2f,
                    rotation = 0f,
                    spin = 0f,
                    tone = 3,
                )
            }
        }
        while (driftBursts.size > MAX_DRIFT_BURST) driftBursts.removeAt(0)
    }

    private fun updateSnow(dt: Float) {
        for (flake in snowflakes) {
            flake.x += sin(elapsed * (0.9f + flake.speed * 8f) + flake.phase) * flake.drift * dt
            flake.y += flake.speed * dt
            if (flake.y > 1.04f) {
                flake.y = -0.04f
                flake.x = random.nextFloat()
            }
            if (flake.x < -0.04f) flake.x += 1.08f
            if (flake.x > 1.04f) flake.x -= 1.08f
        }
        val iterator = snowBursts.iterator()
        while (iterator.hasNext()) {
            val flake = iterator.next()
            flake.age += dt
            if (flake.age >= flake.life) {
                iterator.remove()
                continue
            }
            flake.vx *= (1f - 0.85f * dt).coerceAtLeast(0f)
            flake.vy += 0.28f * dt
            flake.x += flake.vx * dt
            flake.y += flake.vy * dt
            if (flake.y > 1.06f) flake.age = flake.life
        }
    }

    private fun spawnSnowBurst(x: Float, y: Float) {
        repeat(26) {
            val angle = random.nextFloat() * TWO_PI
            val speed = 0.14f + random.nextFloat() * 0.24f
            snowBursts += SnowBurstFlake(
                x = x,
                y = y,
                vx = cos(angle) * speed * 0.85f,
                vy = sin(angle) * speed - 0.10f,
                age = 0f,
                life = 1.05f + random.nextFloat() * 0.85f,
                radiusDp = 1.4f + random.nextFloat() * 1.7f,
                phase = random.nextFloat() * TWO_PI,
            )
        }
        while (snowBursts.size > MAX_SNOW_BURST) snowBursts.removeAt(0)
    }

    private fun updateFireworks(dt: Float) {
        nextAutoLaunch -= dt
        if (nextAutoLaunch <= 0f) {
            if (rockets.size < 3) launchRocket()
            nextAutoLaunch = 1.35f + random.nextFloat() * 0.85f
        }
        val rocketIterator = rockets.iterator()
        while (rocketIterator.hasNext()) {
            val rocket = rocketIterator.next()
            rocket.age += dt
            val progress = (rocket.age / rocket.duration).coerceIn(0f, 1f)
            val eased = 1f - (1f - progress) * (1f - progress)
            rocket.x = lerp(rocket.startX, rocket.targetX, eased)
            rocket.y = lerp(rocket.startY, rocket.targetY, eased)
            if (progress >= 1f) {
                rocketIterator.remove()
                spawnBurst(rocket.targetX, rocket.targetY, rocket.color, 1f)
            }
        }
        val drag = exp(-2.1f * dt)
        val sparkIterator = sparks.iterator()
        while (sparkIterator.hasNext()) {
            val spark = sparkIterator.next()
            spark.age += dt
            if (spark.age >= spark.life) {
                sparkIterator.remove()
                continue
            }
            spark.vx *= drag
            spark.vy = spark.vy * drag + 0.055f * dt
            spark.x += spark.vx * dt / aspect
            spark.y += spark.vy * dt
        }
    }

    private fun launchRocket() {
        val colors = palette()
        val targetX = 0.15f + random.nextFloat() * 0.70f
        val targetY = 0.16f + random.nextFloat() * 0.32f
        val startX = (targetX + (random.nextFloat() - 0.5f) * 0.22f).coerceIn(0.08f, 0.92f)
        rockets += Rocket(
            x = startX,
            y = 1.03f,
            startX = startX,
            startY = 1.03f,
            targetX = targetX,
            targetY = targetY,
            age = 0f,
            duration = 0.72f + random.nextFloat() * 0.28f,
            color = colors[random.nextInt(colors.size)],
        )
    }

    private fun spawnBurst(cx: Float, cy: Float, primary: Color?, scale: Float) {
        val colors = palette()
        val primaryColor = primary ?: colors[random.nextInt(colors.size)]
        val count = 36 + random.nextInt(6)
        repeat(count) { index ->
            val angle = TWO_PI * index / count + (random.nextFloat() - 0.5f) * 0.16f
            val speed = (0.18f + random.nextFloat() * 0.20f) * scale
            val color = when {
                random.nextFloat() < 0.62f -> primaryColor
                else -> colors[random.nextInt(colors.size)]
            }
            sparks += Spark(
                x = cx,
                y = cy,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                age = 0f,
                life = 0.85f + random.nextFloat() * 0.72f,
                color = color,
                radiusDp = 1.4f + random.nextFloat() * 1.2f,
            )
        }
        repeat(7) {
            val angle = random.nextFloat() * TWO_PI
            val speed = (0.055f + random.nextFloat() * 0.055f) * scale
            sparks += Spark(
                x = cx,
                y = cy,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                age = 0f,
                life = 0.55f + random.nextFloat() * 0.4f,
                color = if (effect == HolidayEffect.INDEPENDENCE_DAY) {
                    colors[random.nextInt(colors.size)]
                } else {
                    FireworkWhite
                },
                radiusDp = 1.1f + random.nextFloat() * 0.7f,
            )
        }
        while (sparks.size > MAX_SPARKS) sparks.removeAt(0)
    }

    private fun palette(): List<Color> = when (effect) {
        HolidayEffect.INDEPENDENCE_DAY -> IndependenceColors
        else -> NewYearColors
    }

    fun DrawScope.render(frameNowNanos: Long, isNightMode: Boolean) {
        if (size.width <= 1f || size.height <= 1f) return
        when (effect.family) {
            HolidayFamily.CHRISTMAS -> renderChristmas(isNightMode)
            HolidayFamily.FIREWORKS -> renderFireworks(isNightMode)
            HolidayFamily.DRIFT -> renderDrift(isNightMode)
        }
    }

    private fun DrawScope.renderDrift(isNightMode: Boolean) {
        val width = size.width
        val height = size.height
        drawDriftCorners(width, height, isNightMode)
        for (particle in drift) {
            drawDriftParticle(
                center = Offset(particle.x * width, particle.y * height),
                unit = particle.sizeDp.dp.toPx(),
                rotation = particle.rotation,
                tone = particle.tone,
                alpha = particle.alpha,
                flutter = sin(elapsed * (4.8f + particle.speed * 20f) + particle.phase),
                isNightMode = isNightMode,
            )
        }
        for (burst in driftBursts) {
            val remaining = (1f - burst.age / burst.life).coerceIn(0f, 1f)
            if (remaining <= 0.01f) continue
            val fade = remaining * remaining.coerceAtLeast(0.35f)
            drawDriftParticle(
                center = Offset(burst.x * width, burst.y * height),
                unit = burst.sizeDp.dp.toPx() * (0.62f + 0.38f * remaining),
                rotation = burst.rotation,
                tone = burst.tone,
                alpha = (0.96f * fade).coerceIn(0f, 1f),
                flutter = sin(burst.age * 11f + burst.rotation * 0.02f),
                isNightMode = isNightMode,
            )
        }
    }

    private fun DrawScope.drawDriftParticle(
        center: Offset,
        unit: Float,
        rotation: Float,
        tone: Int,
        alpha: Float,
        flutter: Float,
        isNightMode: Boolean,
    ) {
        when (effect) {
            HolidayEffect.VALENTINES_DAY -> {
                val colors = if (isNightMode) HeartNightColors else HeartLightColors
                drawHeartShape(center, unit, colors[tone % colors.size], alpha, rotation)
            }
            HolidayEffect.ST_PATRICKS_DAY -> {
                if (tone == 3) {
                    val color = if (isNightMode) SparkleGoldNight else SparkleGold
                    val twinkle = 0.70f + 0.30f * sin(elapsed * 3.2f + center.x * 0.021f + center.y * 0.013f)
                    drawSparkleShape(center, unit, color, alpha * twinkle)
                } else {
                    val colors = if (isNightMode) CloverNightColors else CloverLightColors
                    val stem = if (isNightMode) CloverStemNight else CloverStem
                    drawShamrockShape(center, unit, colors[tone % colors.size], stem, alpha, rotation)
                }
            }
            HolidayEffect.EARTH_DAY -> {
                val colors = if (isNightMode) SpringLeafNightColors else SpringLeafLightColors
                drawLeafShape(center, unit, colors[tone % colors.size], alpha, rotation, isNightMode)
            }
            HolidayEffect.HALLOWEEN -> {
                val color = if (isNightMode) BatNightColor else BatLightColor
                drawBatShape(center, unit, color, alpha, rotation, flutter)
            }
            HolidayEffect.THANKSGIVING -> {
                val colors = if (isNightMode) AutumnLeafNightColors else AutumnLeafLightColors
                drawLeafShape(center, unit, colors[tone % colors.size], alpha, rotation, isNightMode)
            }
            else -> Unit
        }
    }

    private fun DrawScope.drawDriftCorners(width: Float, height: Float, isNightMode: Boolean) {
        val margin = 18.dp.toPx()
        val baseY = height - 9.dp.toPx()
        when (effect) {
            HolidayEffect.VALENTINES_DAY -> {
                val colors = if (isNightMode) HeartNightColors else HeartLightColors
                val r = (height * 0.022f).coerceIn(7.dp.toPx(), 15.dp.toPx())
                drawHeartShape(Offset(margin + r * 0.1f, baseY - r), r, colors[0], 0.90f, -12f)
                drawHeartShape(Offset(margin + r * 1.35f, baseY - r * 0.68f), r * 0.58f, colors[2], 0.82f, 10f)
                drawHeartShape(Offset(width - margin - r * 0.8f, baseY - r * 0.95f), r * 0.9f, colors[1], 0.88f, 10f)
            }
            HolidayEffect.ST_PATRICKS_DAY -> {
                val colors = if (isNightMode) CloverNightColors else CloverLightColors
                val stem = if (isNightMode) CloverStemNight else CloverStem
                val gold = if (isNightMode) SparkleGoldNight else SparkleGold
                val r = (height * 0.021f).coerceIn(7.dp.toPx(), 14.dp.toPx())
                drawShamrockShape(Offset(margin + r * 0.8f, baseY - r * 0.9f), r, colors[0], stem, 0.90f, -10f)
                drawShamrockShape(Offset(margin + r * 2.15f, baseY - r * 0.58f), r * 0.60f, colors[1], stem, 0.82f, 18f)
                drawShamrockShape(Offset(width - margin - r * 0.8f, baseY - r * 0.85f), r * 0.86f, colors[1], stem, 0.88f, 12f)
                drawSparkleShape(Offset(width - margin - r * 2.05f, baseY - r * 1.55f), r * 0.26f, gold, 0.82f)
            }
            HolidayEffect.EARTH_DAY -> {
                val plant = (height * 0.050f).coerceIn(22.dp.toPx(), 42.dp.toPx())
                drawSprout(Offset(margin + plant * 0.08f, baseY), plant, 0.92f, isNightMode)
                drawSprout(Offset(margin + plant * 0.62f, baseY), plant * 0.62f, 0.86f, isNightMode)
                drawSprout(Offset(width - margin, baseY), plant * 0.90f, 0.90f, isNightMode, flip = true)
            }
            HolidayEffect.HALLOWEEN, HolidayEffect.THANKSGIVING -> {
                val r = (height * 0.026f).coerceIn(9.dp.toPx(), 18.dp.toPx())
                drawPumpkinShape(Offset(margin + r, baseY - r * 0.82f), r, 0.96f, isNightMode)
                drawPumpkinShape(Offset(margin + r * 2.30f, baseY - r * 0.52f), r * 0.62f, 0.90f, isNightMode)
                drawPumpkinShape(Offset(width - margin - r * 0.95f, baseY - r * 0.80f), r * 0.95f, 0.95f, isNightMode)
            }
            else -> Unit
        }
    }

    private fun DrawScope.drawSprout(
        base: Offset,
        plantHeight: Float,
        alpha: Float,
        isNightMode: Boolean,
        flip: Boolean = false,
    ) {
        val colors = if (isNightMode) SpringLeafNightColors else SpringLeafLightColors
        val direction = if (flip) -1f else 1f
        val top = Offset(base.x + direction * plantHeight * 0.08f, base.y - plantHeight * 0.86f)
        drawLine(
            color = colors[3].copy(alpha = alpha * 0.9f),
            start = base,
            end = top,
            strokeWidth = (plantHeight * 0.075f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
        )
        drawLeafShape(
            center = top,
            size = plantHeight * 0.36f,
            color = colors[1],
            alpha = alpha,
            rotation = direction * -42f,
            isNightMode = isNightMode,
            halfAlong = 1.30f,
            halfAcross = 0.60f,
        )
        drawLeafShape(
            center = top,
            size = plantHeight * 0.31f,
            color = colors[2],
            alpha = alpha,
            rotation = direction * 46f,
            isNightMode = isNightMode,
            halfAlong = 1.20f,
            halfAcross = 0.56f,
        )
    }

    private fun DrawScope.renderChristmas(isNightMode: Boolean) {
        val width = size.width
        val height = size.height
        val baseY = height - 1.dp.toPx()
        val treeHeight = (height * 0.095f).coerceIn(44.dp.toPx(), 76.dp.toPx())
        val margin = 14.dp.toPx()
        val leftX = margin + treeHeight * 0.24f
        drawTree(
            cx = leftX,
            baseY = baseY,
            treeH = treeHeight,
            isNightMode = isNightMode,
            alpha = 0.96f,
        )
        drawTree(
            cx = leftX + treeHeight * 0.36f,
            baseY = baseY,
            treeH = treeHeight * 0.62f,
            isNightMode = isNightMode,
            alpha = 0.92f,
        )
        drawTree(
            cx = width - margin - treeHeight * 0.26f,
            baseY = baseY,
            treeH = treeHeight * 0.90f,
            isNightMode = isNightMode,
            alpha = 0.96f,
        )

        val fill = if (isNightMode) Color.White else SnowFill
        val edge = if (isNightMode) Color(0xFFBFDDF2) else SnowEdge
        for (flake in snowflakes) {
            val center = Offset(flake.x * width, flake.y * height)
            val radius = flake.radiusDp.dp.toPx()
            drawCircle(fill.copy(alpha = flake.alpha), radius, center)
            if (!isNightMode) {
                drawCircle(
                    color = edge.copy(alpha = 0.58f * flake.alpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 0.7.dp.toPx()),
                )
            }
        }
        for (flake in snowBursts) {
            val remaining = 1f - flake.age / flake.life
            if (remaining <= 0f) continue
            val alpha = (remaining * (0.92f - 0.18f * sin(flake.age * 22f + flake.phase))).coerceIn(0f, 1f)
            val center = Offset(flake.x * width, flake.y * height)
            val radius = flake.radiusDp.dp.toPx() * (0.55f + 0.45f * remaining)
            drawCircle(fill.copy(alpha = alpha), radius, center)
            if (!isNightMode) {
                drawCircle(
                    color = edge.copy(alpha = 0.62f * alpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 0.7.dp.toPx()),
                )
            }
        }
    }

    private fun DrawScope.drawTree(
        cx: Float,
        baseY: Float,
        treeH: Float,
        isNightMode: Boolean,
        alpha: Float,
    ) {
        val trunkH = treeH * 0.14f
        val trunkW = treeH * 0.12f
        drawRoundRect(
            color = TrunkBrown.copy(alpha = alpha),
            topLeft = Offset(cx - trunkW / 2f, baseY - trunkH),
            size = Size(trunkW, trunkH),
            cornerRadius = CornerRadius(trunkW * 0.28f, trunkW * 0.28f),
        )
        val treeW = treeH * 0.68f
        val bottomColor = if (isNightMode) EvergreenBrightDeep else EvergreenDeep
        val midColor = if (isNightMode) EvergreenBrightMid else EvergreenMid
        val topColor = if (isNightMode) EvergreenBrightLight else EvergreenLight
        drawTier(
            cx = cx,
            baseY = baseY,
            treeH = treeH,
            apexFraction = 0.46f,
            bottomFraction = 0.11f,
            halfWidth = treeW * 0.50f,
            color = bottomColor.copy(alpha = alpha),
        )
        drawTier(
            cx = cx,
            baseY = baseY,
            treeH = treeH,
            apexFraction = 0.68f,
            bottomFraction = 0.31f,
            halfWidth = treeW * 0.40f,
            color = midColor.copy(alpha = alpha),
        )
        drawTier(
            cx = cx,
            baseY = baseY,
            treeH = treeH,
            apexFraction = 0.88f,
            bottomFraction = 0.52f,
            halfWidth = treeW * 0.29f,
            color = topColor.copy(alpha = alpha),
        )

        val ornaments = listOf(
            Triple(-0.13f, 0.20f, OrnamentGold),
            Triple(0.15f, 0.23f, OrnamentRed),
            Triple(0.04f, 0.39f, OrnamentCream),
            Triple(-0.10f, 0.48f, OrnamentGold),
            Triple(0.09f, 0.62f, OrnamentRed),
            Triple(-0.02f, 0.74f, OrnamentGold),
        )
        val ornamentRadius = (treeH * 0.033f).coerceAtLeast(1.5f)
        for ((xFraction, yFraction, color) in ornaments) {
            drawCircle(
                color = color.copy(alpha = alpha * 0.96f),
                radius = ornamentRadius,
                center = Offset(cx + xFraction * treeH, baseY - yFraction * treeH),
            )
        }

        val starCenter = Offset(cx, baseY - treeH * 0.925f)
        val twinkle = 0.80f + 0.20f * sin(elapsed * 2.4f + cx)
        drawPath(
            path = starPath(starCenter, treeH * 0.075f, treeH * 0.033f),
            color = OrnamentGold.copy(alpha = alpha * twinkle),
        )
    }

    private fun DrawScope.drawTier(
        cx: Float,
        baseY: Float,
        treeH: Float,
        apexFraction: Float,
        bottomFraction: Float,
        halfWidth: Float,
        color: Color,
    ) {
        val path = Path().apply {
            moveTo(cx, baseY - treeH * apexFraction)
            lineTo(cx + halfWidth, baseY - treeH * bottomFraction)
            lineTo(cx - halfWidth, baseY - treeH * bottomFraction)
            close()
        }
        drawPath(path, color)
    }

    private fun starPath(center: Offset, outer: Float, inner: Float): Path = Path().apply {
        for (index in 0 until 10) {
            val radius = if (index % 2 == 0) outer else inner
            val angle = -PI / 2.0 + index * PI / 5.0
            val x = center.x + cos(angle).toFloat() * radius
            val y = center.y + sin(angle).toFloat() * radius
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun DrawScope.renderFireworks(isNightMode: Boolean) {
        val width = size.width
        val height = size.height

        for (rocket in rockets) {
            val x = rocket.x * width
            val y = rocket.y * height
            val tailY = (rocket.y + 0.05f).coerceAtMost(1.03f) * height
            if (!isNightMode) {
                drawLine(
                    color = DarkUnderlay.copy(alpha = 0.18f),
                    start = Offset(x, y),
                    end = Offset(x, tailY),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            drawLine(
                color = rocket.color.copy(alpha = 0.86f),
                start = Offset(x, y),
                end = Offset(x, tailY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = FireworkWhite.copy(alpha = 0.95f),
                radius = 2.2.dp.toPx(),
                center = Offset(x, y),
            )
        }

        for (spark in sparks) {
            val remaining = (1f - spark.age / spark.life).coerceIn(0f, 1f)
            val twinkle = 0.72f + 0.28f * sin(spark.age * 46f + spark.x * 17f)
            val alpha = remaining * twinkle
            if (alpha <= 0.01f) continue
            val x = spark.x * width
            val y = spark.y * height
            val tail = 0.05f
            val tailX = (spark.x - spark.vx * tail / aspect) * width
            val tailY = (spark.y - spark.vy * tail) * height
            val stroke = (spark.radiusDp * 0.95f).dp.toPx()
            if (!isNightMode) {
                drawLine(
                    color = DarkUnderlay.copy(alpha = 0.17f * alpha),
                    start = Offset(tailX, tailY),
                    end = Offset(x, y),
                    strokeWidth = stroke * 2.2f,
                    cap = StrokeCap.Round,
                )
            }
            drawLine(
                color = spark.color.copy(alpha = alpha),
                start = Offset(tailX, tailY),
                end = Offset(x, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val radius = spark.radiusDp.dp.toPx() * (0.62f + 0.38f * remaining)
            if (!isNightMode) {
                drawCircle(
                    color = DarkUnderlay.copy(alpha = 0.15f * alpha),
                    radius = radius * 1.9f,
                    center = Offset(x, y),
                )
            }
            drawCircle(
                color = spark.color.copy(alpha = alpha),
                radius = radius,
                center = Offset(x, y),
            )
        }
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction
}

private fun DrawScope.drawHeartShape(
    center: Offset,
    size: Float,
    color: Color,
    alpha: Float,
    rotation: Float,
) {
    rotate(degrees = rotation, pivot = center) {
        drawPath(heartPath(center, size), color.copy(alpha = alpha))
        drawCircle(
            color = Color.White.copy(alpha = alpha * 0.20f),
            radius = (size * 0.16f).coerceAtLeast(0.8f),
            center = Offset(center.x - size * 0.34f, center.y - size * 0.30f),
        )
    }
}

private fun DrawScope.drawShamrockShape(
    center: Offset,
    size: Float,
    color: Color,
    stemColor: Color,
    alpha: Float,
    rotation: Float,
) {
    rotate(degrees = rotation, pivot = center) {
        drawLine(
            color = stemColor.copy(alpha = alpha * 0.95f),
            start = Offset(center.x, center.y + size * 0.10f),
            end = Offset(center.x + size * 0.14f, center.y + size * 1.20f),
            strokeWidth = (size * 0.14f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round,
        )
        val leaflet = (size * 0.46f).coerceAtLeast(1.5f)
        val distance = size * 0.50f
        for (index in 0 until 3) {
            val angle = -PI / 2.0 + index * TWO_PI / 3.0
            val leafCenter = Offset(
                center.x + cos(angle).toFloat() * distance,
                center.y + sin(angle).toFloat() * distance,
            )
            drawCircle(color.copy(alpha = alpha), leaflet, leafCenter)
        }
        drawCircle(Color.White.copy(alpha = alpha * 0.16f), leaflet * 0.24f, center)
    }
}

private fun DrawScope.drawSparkleShape(
    center: Offset,
    size: Float,
    color: Color,
    alpha: Float,
) {
    drawPath(sparklePath(center, size), color.copy(alpha = alpha))
}

private fun DrawScope.drawLeafShape(
    center: Offset,
    size: Float,
    color: Color,
    alpha: Float,
    rotation: Float,
    isNightMode: Boolean,
    halfAlong: Float = 1.32f,
    halfAcross: Float = 0.58f,
) {
    val length = size * halfAlong
    val width = size * halfAcross
    rotate(degrees = rotation, pivot = center) {
        drawPath(leafPath(center, length, width), color.copy(alpha = alpha))
        drawLine(
            color = LeafVein.copy(alpha = alpha * if (isNightMode) 0.42f else 0.30f),
            start = Offset(center.x, center.y - length * 0.66f),
            end = Offset(center.x, center.y + length * 0.78f),
            strokeWidth = (size * 0.075f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawBatShape(
    center: Offset,
    size: Float,
    color: Color,
    alpha: Float,
    rotation: Float,
    flutter: Float,
) {
    rotate(degrees = rotation, pivot = center) {
        drawPath(batPath(center, size, flutter), color.copy(alpha = alpha))
    }
}

private fun DrawScope.drawPumpkinShape(
    center: Offset,
    radius: Float,
    alpha: Float,
    isNightMode: Boolean,
) {
    val bodyColor = if (isNightMode) PumpkinOrangeNight else PumpkinOrange
    val ribColor = if (isNightMode) PumpkinRibNight else PumpkinRib
    val stemColor = PumpkinStem.copy(alpha = alpha)
    drawRoundRect(
        color = stemColor,
        topLeft = Offset(center.x - radius * 0.11f, center.y - radius * 1.15f),
        size = Size(radius * 0.22f, radius * 0.40f),
        cornerRadius = CornerRadius(radius * 0.08f, radius * 0.08f),
    )
    val bodyTop = center.y - radius * 0.82f
    val bodySize = Size(radius * 2f, radius * 1.64f)
    drawOval(
        color = bodyColor.copy(alpha = alpha),
        topLeft = Offset(center.x - radius, bodyTop),
        size = bodySize,
    )
    val ribStroke = (radius * 0.10f).coerceAtLeast(1f)
    drawOval(
        color = ribColor.copy(alpha = alpha * 0.50f),
        topLeft = Offset(center.x - radius * 0.46f, bodyTop + radius * 0.14f),
        size = Size(radius * 0.34f, radius * 1.36f),
        style = Stroke(width = ribStroke),
    )
    drawOval(
        color = ribColor.copy(alpha = alpha * 0.50f),
        topLeft = Offset(center.x + radius * 0.12f, bodyTop + radius * 0.14f),
        size = Size(radius * 0.34f, radius * 1.36f),
        style = Stroke(width = ribStroke),
    )
}

private fun heartPath(center: Offset, size: Float): Path = Path().apply {
    moveTo(center.x, center.y + size * 0.82f)
    cubicTo(
        center.x - size * 1.15f, center.y + size * 0.12f,
        center.x - size * 0.92f, center.y - size * 0.72f,
        center.x, center.y - size * 0.20f,
    )
    cubicTo(
        center.x + size * 0.92f, center.y - size * 0.72f,
        center.x + size * 1.15f, center.y + size * 0.12f,
        center.x, center.y + size * 0.82f,
    )
    close()
}

private fun leafPath(center: Offset, length: Float, width: Float): Path = Path().apply {
    moveTo(center.x, center.y - length)
    cubicTo(
        center.x + width, center.y - length * 0.45f,
        center.x + width * 0.90f, center.y + length * 0.45f,
        center.x, center.y + length,
    )
    cubicTo(
        center.x - width * 0.90f, center.y + length * 0.45f,
        center.x - width, center.y - length * 0.45f,
        center.x, center.y - length,
    )
    close()
}

private fun batPath(center: Offset, span: Float, flap: Float): Path {
    val cx = center.x
    val cy = center.y
    val tipY = cy - span * 0.06f - flap * span * 0.20f
    return Path().apply {
        moveTo(cx - span, tipY)
        quadraticTo(cx - span * 0.56f, cy - span * 0.52f, cx - span * 0.16f, cy - span * 0.22f)
        lineTo(cx - span * 0.16f, cy - span * 0.42f)
        lineTo(cx - span * 0.04f, cy - span * 0.24f)
        lineTo(cx, cy - span * 0.30f)
        lineTo(cx + span * 0.04f, cy - span * 0.24f)
        lineTo(cx + span * 0.16f, cy - span * 0.42f)
        lineTo(cx + span * 0.16f, cy - span * 0.22f)
        quadraticTo(cx + span * 0.56f, cy - span * 0.52f, cx + span, tipY)
        quadraticTo(cx + span * 0.62f, cy + span * 0.08f, cx + span * 0.48f, cy + span * 0.30f)
        quadraticTo(cx + span * 0.34f, cy + span * 0.06f, cx + span * 0.20f, cy + span * 0.32f)
        quadraticTo(cx + span * 0.10f, cy + span * 0.16f, cx, cy + span * 0.46f)
        quadraticTo(cx - span * 0.10f, cy + span * 0.16f, cx - span * 0.20f, cy + span * 0.32f)
        quadraticTo(cx - span * 0.34f, cy + span * 0.06f, cx - span * 0.48f, cy + span * 0.30f)
        quadraticTo(cx - span * 0.62f, cy + span * 0.08f, cx - span, tipY)
        close()
    }
}

private fun sparklePath(center: Offset, size: Float): Path = Path().apply {
    val outer = size * 1.65f
    val inner = (size * 0.34f).coerceAtLeast(0.6f)
    for (index in 0 until 8) {
        val radius = if (index % 2 == 0) outer else inner
        val angle = -PI / 2.0 + index * PI / 4.0
        val x = center.x + cos(angle).toFloat() * radius
        val y = center.y + sin(angle).toFloat() * radius
        if (index == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
