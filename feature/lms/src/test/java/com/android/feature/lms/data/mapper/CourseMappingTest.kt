package com.android.feature.lms.data.mapper

import com.android.core.common.Constant
import com.android.feature.lms.data.remote.dto.CourseClassDto
import com.android.feature.lms.data.remote.dto.CourseCountsDto
import com.android.feature.lms.data.remote.dto.CourseDto
import com.android.feature.lms.data.remote.dto.CourseOwnerDto
import com.android.feature.lms.data.remote.dto.CourseProgressDto
import com.android.feature.lms.data.remote.dto.TopicDto
import com.android.feature.lms.domain.model.ClassworkKind
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.materialDto
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How a course survives the shapes the backend actually sends it in.
 *
 * Almost every field on `CourseDto` has two or three possible keys — the nested `class`/`owner`/
 * `counts` objects the API sends today, and the flat `className`/`teacherName`/`materialCount`
 * fallbacks kept for the shapes it used to send. The order inside each chain is the whole contract:
 * getting it backwards does not crash, it quietly shows the wrong rombel or a blank teacher. So each
 * alternative is asserted winning in its own right, not just the happy shape.
 */
class CourseMappingTest {

    private val cdn = Constant.BASE_URL_S3

    // ---- the nested shape wins ----

    @Test
    fun `the nested class, owner and counts objects are read first`() {
        val course = CourseDto(
            id = "course-1",
            title = "Matematika Peminatan",
            name = "ignored-name",
            subject = "Matematika",
            subjectName = "ignored-subject",
            clazz = CourseClassDto(name = "XII IPA 1", grade = 12, academicYear = "2026/2027"),
            className = "ignored-class",
            rombel = "ignored-rombel",
            owner = CourseOwnerDto(name = "Sri Wahyuni"),
            teacherName = "ignored-teacher",
            ownerName = "ignored-owner",
            counts = CourseCountsDto(materials = 7, assignments = 3),
            materialCount = 99,
            assignmentCount = 99,
        ).toDomain()

        assertEquals("Matematika Peminatan", course.name)
        assertEquals("Matematika", course.subject)
        assertEquals("XII IPA 1", course.className)
        assertEquals("Sri Wahyuni", course.teacherName)
        assertEquals(7, course.materialCount)
        assertEquals(3, course.assignmentCount)
    }

    // ---- each fallback, on its own ----

    @Test
    fun `a course sent without a title falls back to its name`() {
        assertEquals("Fisika Dasar", CourseDto(name = "Fisika Dasar").toDomain().name)
    }

    @Test
    fun `a course sent without a subject falls back to subjectName`() {
        assertEquals("Fisika", CourseDto(subjectName = "Fisika").toDomain().subject)
    }

    /** `class.name`, then the flat `className`, then the older `rombel` — in that order. */
    @Test
    fun `the rombel is read from className when there is no class object`() {
        assertEquals("XI IPS 2", CourseDto(className = "XI IPS 2", rombel = "ignored").toDomain().className)
    }

    @Test
    fun `the rombel falls all the way back to the rombel key`() {
        assertEquals("XI IPS 2", CourseDto(rombel = "XI IPS 2").toDomain().className)
    }

    @Test
    fun `the teacher is read from teacherName when there is no owner object`() {
        assertEquals("Budi", CourseDto(teacherName = "Budi", ownerName = "ignored").toDomain().teacherName)
    }

    @Test
    fun `the teacher falls all the way back to ownerName`() {
        assertEquals("Budi", CourseDto(ownerName = "Budi").toDomain().teacherName)
    }

    @Test
    fun `the classwork counts fall back to their flat keys and then to zero`() {
        val flat = CourseDto(materialCount = 5, assignmentCount = 2).toDomain()
        assertEquals(5, flat.materialCount)
        assertEquals(2, flat.assignmentCount)

        val absent = CourseDto().toDomain()
        assertEquals(0, absent.materialCount)
        assertEquals(0, absent.assignmentCount)
    }

    /** The grade is the one chain that reads the flat key *first* and the class object second. */
    @Test
    fun `the grade prefers its own key and falls back to the class object`() {
        assertEquals(11, CourseDto(grade = 11, clazz = CourseClassDto(grade = 12)).toDomain().grade)
        assertEquals(12, CourseDto(grade = null, clazz = CourseClassDto(grade = 12)).toDomain().grade)
        assertEquals(0, CourseDto().toDomain().grade)
    }

    @Test
    fun `the academic year falls back to the class object`() {
        assertEquals("2026/2027", CourseDto(clazz = CourseClassDto(academicYear = "2026/2027")).toDomain().academicYear)
        assertEquals("2025/2026", CourseDto(academicYear = "2025/2026").toDomain().academicYear)
        assertEquals("", CourseDto().toDomain().academicYear)
    }

    @Test
    fun `progress comes from the server's own myProgress and is zero when it is absent`() {
        val withProgress = CourseDto(myProgress = CourseProgressDto(completed = 3, total = 8)).toDomain()
        assertEquals(3, withProgress.progressCompleted)
        assertEquals(8, withProgress.progressTotal)

        val without = CourseDto().toDomain()
        assertEquals(0, without.progressCompleted)
        assertEquals(0, without.progressTotal)
    }

    // ---- image resolution ----

    @Test
    fun `a relative cover is resolved against the asset host`() {
        assertEquals("${cdn}covers/matematika.png", CourseDto(coverImage = "covers/matematika.png").toDomain().coverImage)
    }

    /** An absolute URL is already a target — prefixing it would produce a 404 that looks like a typo. */
    @Test
    fun `a cover that is already a URL is passed through untouched`() {
        val absolute = "https://images.test/cover.png"
        assertEquals(absolute, CourseDto(coverImage = absolute).toDomain().coverImage)
    }

    @Test
    fun `a blank or missing image resolves to nothing rather than to the bare host`() {
        assertEquals("", CourseDto(coverImage = "   ").toDomain().coverImage)
        assertEquals("", CourseDto(coverImage = null).toDomain().coverImage)
        assertEquals("", CourseDto(owner = CourseOwnerDto(name = "Budi", image = "")).toDomain().teacherImage)
    }

    @Test
    fun `a teacher avatar is resolved against the asset host too`() {
        val course = CourseDto(owner = CourseOwnerDto(name = "Budi", image = "avatars/budi.jpg")).toDomain()
        assertEquals("${cdn}avatars/budi.jpg", course.teacherImage)
    }

    // ---- the detail shape shares the chains and adds its own fields ----

    @Test
    fun `the course header resolves its identity through the same chains`() {
        val detail = CourseDto(
            name = "Fisika Dasar",
            subjectName = "Fisika",
            rombel = "XI IPS 2",
            ownerName = "Budi",
            description = "Kelas pengayaan",
            counts = CourseCountsDto(students = 32),
            coverImage = "covers/fisika.png",
        ).toDetail()

        assertEquals("Fisika Dasar", detail.name)
        assertEquals("Fisika", detail.subject)
        assertEquals("XI IPS 2", detail.className)
        assertEquals("Budi", detail.teacherName)
        assertEquals("Kelas pengayaan", detail.description)
        assertEquals(32, detail.studentCount)
        assertEquals("${cdn}covers/fisika.png", detail.coverImage)
    }

    @Test
    fun `a header with no counts object reports no students rather than guessing`() {
        assertEquals(0, CourseDto().toDetail().studentCount)
        assertEquals("", CourseDto().toDetail().description)
    }

    // ---- the list shapes around it ----

    /**
     * The list shape, distinct from `toDetail()`: it carries the grouping keys the classwork feed
     * needs and nothing else. `isCompleted` is read first, `completed` is the older key.
     */
    @Test
    fun `a material list item carries its grouping keys and completion`() {
        val material = materialDto(id = "material-2", type = "VIDEO", topicId = "topic-3", order = 4, isCompleted = true)
            .toDomain()

        assertEquals("material-2", material.id)
        assertEquals(MaterialType.VIDEO, material.type)
        assertEquals("topic-3", material.topicId)
        assertEquals(4, material.order)
        assertEquals(true, material.isCompleted)
    }

    @Test
    fun `a material completion falls back to the older completed key and then to not done`() {
        assertEquals(true, materialDto(isCompleted = null, completed = true).toDomain().isCompleted)
        assertEquals(false, materialDto(isCompleted = null, completed = null).toDomain().isCompleted)
    }

    @Test
    fun `an ungrouped material keeps a null topic rather than inventing one`() {
        val material = materialDto(topicId = null, order = null).toDomain()

        assertEquals(null, material.topicId)
        assertEquals(0, material.order)
    }

    @Test
    fun `a topic maps to its title and its position`() {
        val topic = TopicDto(id = "topic-1", title = "Bab 1 Turunan", order = 2).toDomain()

        assertEquals("topic-1", topic.id)
        assertEquals("Bab 1 Turunan", topic.title)
        assertEquals(2, topic.order)
    }

    @Test
    fun `a topic with nothing but an id still maps`() {
        val topic = TopicDto(id = "topic-1").toDomain()

        assertEquals("", topic.title)
        assertEquals(0, topic.order)
    }

    /** The server's reorder enum is the uppercase kind name — anything else is a 400. */
    @Test
    fun `a reorder entry sends its kind as the enum name`() {
        val item = ReorderClassworkEntry(
            kind = ClassworkKind.QUIZ,
            id = "quiz-1",
            order = 3,
            topicId = "topic-1",
        ).toDto()

        assertEquals("QUIZ", item.kind)
        assertEquals("quiz-1", item.id)
        assertEquals(3, item.order)
        assertEquals("topic-1", item.topicId)
    }

    @Test
    fun `an ungrouped reorder entry carries a null topic`() {
        val item = ReorderClassworkEntry(ClassworkKind.MATERIAL, "material-1", order = 0, topicId = null).toDto()

        assertEquals("MATERIAL", item.kind)
        assertEquals(null, item.topicId)
    }
}
