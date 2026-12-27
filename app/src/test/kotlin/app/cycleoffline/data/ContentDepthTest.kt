package app.cycleoffline.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

/**
 * Wave E content-depth tests: consult branching corpus, long-form
 * articles and guides, and the 67-entry symptom catalog.
 *
 * Pure JVM: content objects only, no Android, no Room. Counts assert
 * floors (so content can grow) except where the wave contract is exact
 * (67 symptoms, 15 guides, legacy symptom labels).
 */
class ContentDepthTest {

    // ---- Consult ----------------------------------------------------

    @Test
    fun consultExpandsWellBeyondExisting150() {
        // Existing flat guide is untouched and still 150.
        assertEquals(150, ConsultGuide.all.size)
        // New branching corpus adds at least 250 original nodes.
        assertTrue(
            "expected >=250 new consult nodes, was ${ConsultContent.nodes.size}",
            ConsultContent.nodes.size >= 250,
        )
        assertTrue(
            "expected 12-20 consult groups, was ${ConsultContent.groups.size}",
            ConsultContent.groups.size in 12..20,
        )
    }

    @Test
    fun consultIdsUniqueAndQuestionsDoNotDuplicateExisting() {
        val ids = ConsultContent.nodes.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        val groupIds = ConsultContent.groups.map { it.id }
        assertEquals(groupIds.size, groupIds.toSet().size)
        val existingQuestions = ConsultGuide.all.map { it.question }.toSet()
        val overlap = ConsultContent.nodes.map { it.question }
            .filter { it in existingQuestions }
        assertTrue("new nodes duplicate existing questions: $overlap", overlap.isEmpty())
    }

    @Test
    fun everyConsultNextIdResolvesAndBranches() {
        val ids = ConsultContent.nodes.map { it.id }.toSet()
        for (node in ConsultContent.nodes) {
            assertTrue("${node.id} has no follow-ups", node.nextIds.isNotEmpty())
            assertTrue(
                "${node.id} branches to itself",
                node.id !in node.nextIds,
            )
            for (nextId in node.nextIds) {
                assertTrue("${node.id} -> $nextId does not resolve", nextId in ids)
                assertNotNull(ConsultContent.node(nextId))
            }
            assertEquals(
                node.nextIds.size,
                ConsultContent.nextNodes(node).size,
            )
        }
        // Branching is real: at least some nodes bridge to another group.
        val groupOf = ConsultContent.nodes.associate { it.id to it.groupId }
        val bridges = ConsultContent.nodes.count { node ->
            node.nextIds.any { groupOf[it] != node.groupId }
        }
        assertTrue("expected cross-group bridges, was $bridges", bridges >= 18)
    }

    @Test
    fun everyGroupHasStartersAndNodes() {
        for (group in ConsultContent.groups) {
            val nodes = ConsultContent.nodesInGroup(group.id)
            assertTrue("${group.id} is empty", nodes.isNotEmpty())
            val starters = ConsultContent.starters(group.id)
            assertTrue("${group.id} has no starters", starters.isNotEmpty())
            assertTrue(starters.all { it.groupId == group.id })
            assertNotNull(ConsultContent.group(group.id))
        }
        // Every node belongs to a declared group.
        val groupIds = ConsultContent.groups.map { it.id }.toSet()
        assertTrue(ConsultContent.nodes.all { it.groupId in groupIds })
    }

    @Test
    fun everyConsultAnswerKeepsSelvaneStructure() {
        for (node in ConsultContent.nodes) {
            assertTrue("${node.id} answer blank", node.answer.isNotBlank())
            assertTrue("${node.id} whatToLog blank", node.whatToLog.isNotBlank())
            assertTrue("${node.id} commonlyNormal blank", node.commonlyNormal.isNotBlank())
            assertTrue("${node.id} seeClinician blank", node.seeClinician.isNotBlank())
            assertTrue("${node.id} question blank", node.question.endsWith("?"))
        }
        assertEquals(ConsultGuide.DISCLAIMER, ConsultContent.DISCLAIMER)
        assertTrue(ConsultContent.DISCLAIMER.contains("not a diagnosis"))
    }

    @Test
    fun consultSearchFindsAndRanks() {
        assertEquals(ConsultContent.nodes.size, ConsultContent.search("").size)
        val movement = ConsultContent.search("reduced movements")
        assertTrue(movement.isNotEmpty())
        assertTrue(
            "top hit should be about movement: ${movement.first().question}",
            movement.first().question.lowercase().contains("movement") ||
                movement.first().keywords.contains("movement"),
        )
        val nausea = ConsultContent.search("nausea")
        assertTrue(nausea.isNotEmpty())
        assertTrue(ConsultContent.search("zzzznotaword").isEmpty())
        // Tokenised AND: both words must be present somewhere in the node.
        val both = ConsultContent.search("pelvic floor")
        assertTrue(both.isNotEmpty())
        assertTrue(both.all { node ->
            val hay = (node.question + node.answer + node.keywords).lowercase()
            "pelvic" in hay && "floor" in hay
        })
    }

    // ---- Articles and guides ----------------------------------------

    @Test
    fun articlesExpandFrom10ToCredibleSet() {
        assertEquals(10, Content.articles.size)
        assertTrue(
            "expected >=50 long articles, was ${Articles.all.size}",
            Articles.all.size >= 50,
        )
        val ids = Articles.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        val titles = Articles.all.map { it.title }
        assertEquals(titles.size, titles.toSet().size)
    }

    @Test
    fun everyArticleHasRealBodyTagsAndHonestMinutes() {
        for (article in Articles.all) {
            val paragraphs = article.body.split("\n\n").filter { it.isNotBlank() }
            assertTrue(
                "${article.id} needs multi-paragraph body, was ${paragraphs.size}",
                paragraphs.size >= 3,
            )
            val words = article.body.replace("##", "").split(Regex("\\s+"))
                .filter { it.isNotBlank() }.size
            assertTrue("${article.id} body too thin: $words words", words >= 110)
            // Minutes must be honest: ceil(words / 170), at least 1.
            val expected = maxOf(1, ceil(words / 170.0).toInt())
            assertEquals("${article.id} minutes", expected, article.minutes)
            assertTrue("${article.id} phaseTags empty", article.phaseTags.isNotEmpty())
            assertTrue("${article.id} symptomTags empty", article.symptomTags.isNotEmpty())
            assertTrue("${article.id} category blank", article.category.isNotBlank())
            assertTrue("${article.id} section blank", article.section.isNotBlank())
            assertTrue(
                "${article.id} referencesNote blank",
                article.referencesNote.isNotBlank(),
            )
            // Symptom tags must be real catalog slugs (symptom -> reading).
            for (tag in article.symptomTags) {
                assertNotNull(
                    "${article.id} symptom tag $tag not in Symptoms67",
                    Symptoms67.byIconKey(tag),
                )
            }
        }
    }

    @Test
    fun articleSearchAndFiltersWork() {
        assertEquals(Articles.all.size, Articles.search("").size)
        assertTrue(Articles.search("fertile window").isNotEmpty())
        assertTrue(Articles.search("zzzznotaword").isEmpty())
        assertTrue(Articles.byCategory("Pregnancy").isNotEmpty())
        assertTrue(
            Articles.byCategory("Pregnancy")
                .all { it.category == "Pregnancy" },
        )
        assertTrue(Articles.byPhase("postpartum").isNotEmpty())
        assertTrue(Articles.byPhase("postpartum").all { "postpartum" in it.phaseTags })
        assertTrue(Articles.bySymptom("cramps").isNotEmpty())
        val combined = Articles.filter(
            category = "Pregnancy",
            phaseTag = "trimester-3",
        )
        assertTrue(combined.isNotEmpty())
        assertTrue(
            combined.all {
                it.category == "Pregnancy" && "trimester-3" in it.phaseTags
            },
        )
        assertEquals(Articles.all.size, Articles.filter().size)
    }

    @Test
    fun symptomSurfacingAndRelatedReadingWork() {
        val reduced = Symptoms67.byIconKey("reduced-movements")
        assertNotNull(reduced)
        assertTrue(
            "reduced movements must surface reading",
            Articles.forSymptom(reduced!!).isNotEmpty(),
        )
        val faint = Symptoms67.byIconKey("test-faint")
        assertNotNull(faint)
        assertTrue(Articles.forSymptom(faint!!).isNotEmpty())
        val first = Articles.all.first()
        val related = Articles.related(first)
        assertTrue(related.isNotEmpty())
        assertTrue(related.none { it.id == first.id })
        assertTrue(related.size <= 3)
    }

    @Test
    fun guidesAreExactly15WithRealSteps() {
        assertEquals(15, Guides.all.size)
        val ids = Guides.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (guide in Guides.all) {
            assertTrue("${guide.id} title blank", guide.title.isNotBlank())
            assertTrue("${guide.id} subtitle blank", guide.subtitle.isNotBlank())
            assertTrue(
                "${guide.id} needs at least 4 steps",
                guide.steps.size >= 4,
            )
            assertTrue(guide.steps.all { it.isNotBlank() })
            assertNotNull(Guides.byId(guide.id))
        }
        assertTrue(Guides.search("sleep").isNotEmpty())
        assertEquals(15, Guides.search("").size)
    }

    // ---- Symptoms -----------------------------------------------------

    @Test
    fun symptomCatalogIsExactly67WithUniqueStableIds() {
        assertEquals(67, Symptoms67.all.size)
        val ids = Symptoms67.all.map { it.id }
        assertEquals(67, ids.toSet().size)
        assertEquals((1..67).toList(), ids.sorted())
        val labels = Symptoms67.all.map { it.label }
        assertEquals(67, labels.toSet().size)
        val iconKeys = Symptoms67.all.map { it.iconKey }
        assertEquals(67, iconKeys.toSet().size)
        for (symptom in Symptoms67.all) {
            assertTrue(symptom.label.isNotBlank())
            assertTrue(symptom.category.isNotBlank())
            assertTrue(symptom.iconKey.isNotBlank())
            assertEquals(symptom, Symptoms67.byId(symptom.id))
            assertEquals(symptom, Symptoms67.byLabel(symptom.label))
            assertEquals(symptom, Symptoms67.byIconKey(symptom.iconKey))
        }
    }

    @Test
    fun legacy30LabelsPreservedVerbatimForLoggedHistory() {
        // History is stored as label strings (symptomsCsv), so every
        // legacy label/category pair must survive byte-identical.
        val legacy = Content.symptomCatalog.flatMap { (category, labels) ->
            labels.map { category to it }
        }
        assertEquals(30, legacy.size)
        for ((category, label) in legacy) {
            val found = Symptoms67.byLabel(label)
            assertNotNull("legacy label missing: $label", found)
            assertEquals("legacy category changed for $label", category, found!!.category)
            assertEquals(label, found.label)
        }
    }

    @Test
    fun structuredPregnancyTestEntriesExist() {
        val tests = Symptoms67.byCategory("Pregnancy test")
        assertEquals(4, tests.size)
        val labels = tests.map { it.label }.toSet()
        assertTrue("Pregnancy test: negative" in labels)
        assertTrue("Pregnancy test: positive" in labels)
        assertTrue("Pregnancy test: faint line" in labels)
        assertTrue("Pregnancy test: unclear" in labels)
        assertTrue(Symptoms67.search("pregnancy test").size >= 4)
    }

    @Test
    fun symptomCategoriesSearchAndFrequentFirst() {
        assertEquals(
            Symptoms67.all.size,
            Symptoms67.categories.sumOf { Symptoms67.byCategory(it).size },
        )
        assertEquals(67, Symptoms67.search("").size)
        assertTrue(Symptoms67.search("cramps").any { it.label == "Cramps" })
        assertTrue(Symptoms67.search("zzzznotaword").isEmpty())
        val ordered = Symptoms67.frequentFirst(listOf("Cramps", "Low", "Not a symptom"))
        assertEquals(67, ordered.size)
        assertEquals("Cramps", ordered[0].label)
        assertEquals("Low", ordered[1].label)
        assertEquals(67, ordered.map { it.id }.toSet().size)
    }
}
