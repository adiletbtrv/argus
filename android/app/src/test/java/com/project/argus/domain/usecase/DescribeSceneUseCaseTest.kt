package com.project.argus.domain.usecase

import com.project.argus.domain.model.BoundingBox2D
import com.project.argus.domain.model.DetectedObstacle
import com.project.argus.domain.model.DistanceCategory
import com.project.argus.domain.model.HorizontalZone
import com.project.argus.domain.model.SpatialHazard
import com.project.argus.domain.model.VisionFrameResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DescribeSceneUseCaseTest {

    private val useCase = DescribeSceneUseCase()

    @Test
    fun emptyOrNullFrame_returnsClearPathPrompt() {
        assertEquals("Не удалось получить изображение", useCase(null))
        assertEquals("Не удалось распознать объекты впереди", useCase(VisionFrameResult()))
    }

    @Test
    fun stairsHazard_isAnnouncedFirstBeforeTopObstacles() {
        val frame = VisionFrameResult(
            spatialHazards = listOf(SpatialHazard.StairsAhead(0.88f)),
            obstacles = listOf(
                DetectedObstacle(
                    id = 0,
                    label = "person",
                    confidence = 0.90f,
                    boundingBox = BoundingBox2D(200f, 100f, 440f, 450f),
                    zone = HorizontalZone.CENTER,
                    estimatedDistanceCategory = DistanceCategory.MEDIUM
                )
            )
        )

        val text = useCase(frame)
        assertEquals("Впереди лестница, прямо рядом человек", text)
    }

    @Test
    fun wallAndDoorwayHazards_produceConciseRussianDescriptions() {
        val wallFrame = VisionFrameResult(
            spatialHazards = listOf(SpatialHazard.WallProximity(0.80f))
        )
        assertEquals("Впереди глухая стена", useCase(wallFrame))

        val doorFrame = VisionFrameResult(
            spatialHazards = listOf(SpatialHazard.DoorAhead(0.75f))
        )
        assertEquals("Впереди дверной проем", useCase(doorFrame))
    }

    @Test
    fun capsObstaclesAtTopTwoByDangerAndProximityWithTranslatedZoneAndDistance() {
        val frame = VisionFrameResult(
            obstacles = listOf(
                DetectedObstacle(
                    id = 0,
                    label = "sports ball",
                    confidence = 0.92f,
                    boundingBox = BoundingBox2D(10f, 200f, 150f, 350f),
                    zone = HorizontalZone.LEFT,
                    estimatedDistanceCategory = DistanceCategory.FAR
                ),
                DetectedObstacle(
                    id = 1,
                    label = "chair",
                    confidence = 0.85f,
                    boundingBox = BoundingBox2D(450f, 200f, 620f, 440f),
                    zone = HorizontalZone.RIGHT,
                    estimatedDistanceCategory = DistanceCategory.NEAR
                ),
                DetectedObstacle(
                    id = 2,
                    label = "person",
                    confidence = 0.88f,
                    boundingBox = BoundingBox2D(220f, 100f, 420f, 450f),
                    zone = HorizontalZone.CENTER,
                    estimatedDistanceCategory = DistanceCategory.MEDIUM
                )
            )
        )

        val text = useCase(frame)
        assertEquals("Прямо рядом человек, справа вплотную стул", text)
        assertFalse("Third lower-priority obstacle must be omitted for brevity", text.contains("мяч"))
    }
}
