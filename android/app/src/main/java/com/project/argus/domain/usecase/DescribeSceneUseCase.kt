package com.project.argus.domain.usecase

import com.project.argus.domain.model.DetectedObstacle
import com.project.argus.domain.model.DistanceCategory
import com.project.argus.domain.model.HorizontalZone
import com.project.argus.domain.model.ObstacleTranslator
import com.project.argus.domain.model.SpatialHazard
import com.project.argus.domain.model.VisionFrameResult
import java.util.Locale

// Builds a concise Russian scene summary for on-demand single-frame inspection.
class DescribeSceneUseCase {

    operator fun invoke(frame: VisionFrameResult?): String {
        if (frame == null) return CLEAR_PATH_TEXT

        val parts = ArrayList<String>(4)

        when {
            frame.spatialHazards.any { it is SpatialHazard.StairsAhead } -> {
                parts.add("впереди лестница")
            }
            frame.spatialHazards.any { it is SpatialHazard.WallProximity } -> {
                parts.add("впереди глухая стена")
            }
        }

        if (frame.spatialHazards.any { it is SpatialHazard.DoorAhead }) {
            parts.add("впереди дверной проем")
        }

        val topObstacles = frame.obstacles
            .sortedWith(
                compareByDescending<DetectedObstacle> { it.dangerPriority }
                    .thenBy { it.estimatedDistanceCategory.ordinal }
                    .thenByDescending { it.confidence }
            )
            .take(MAX_OBSTACLES)

        for (obstacle in topObstacles) {
            val zoneWord = when (obstacle.zone) {
                HorizontalZone.LEFT -> "слева"
                HorizontalZone.CENTER -> "прямо"
                HorizontalZone.RIGHT -> "справа"
            }
            val distWord = when (obstacle.estimatedDistanceCategory) {
                DistanceCategory.NEAR -> "вплотную"
                DistanceCategory.MEDIUM -> "рядом"
                DistanceCategory.FAR -> "вдалеке"
            }
            val translated = ObstacleTranslator.translate(obstacle.label)
            parts.add("$zoneWord $distWord $translated")
        }

        if (parts.isEmpty()) return CLEAR_PATH_TEXT

        val joined = parts.joinToString(", ")
        return joined.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }
    }

    companion object {
        const val CLEAR_PATH_TEXT = "Перед вами свободно"
        private const val MAX_OBSTACLES = 2
    }
}
