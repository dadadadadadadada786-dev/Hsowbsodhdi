package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class WebsiteProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val prompt: String = "",
    val stylePreset: String = "",
    val summary: String = "",
    val htmlContent: String = "",
    val revisionCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GeneratedWebsite(
    val title: String,
    val summary: String,
    val category: String,
    val htmlContent: String
)

enum class StylePreset(val label: String, val guidance: String) {
    MODERN_SAAS(
        label = "Vibrant SaaS",
        guidance = "Sleek dark-or-gradient tech SaaS aesthetic, sharp glass cards, bold hero CTA, feature bento grid, pricing comparison, FAQ accordion."
    ),
    MINIMAL_LIGHT(
        label = "Minimal Light",
        guidance = "Airy high-contrast editorial white and warm stone palette, crisp hairline borders, generous whitespace, refined serif/sans pairing."
    ),
    DARK_CYBER(
        label = "Dark Studio",
        guidance = "Deep midnight slate canvas (#0B1020), luminous cyan and electric indigo accents, subtle grid backdrop, glowing interactive cards."
    ),
    WARM_ORGANIC(
        label = "Warm Editorial",
        guidance = "Earthy terracotta, cream, and forest tones, inviting rounded cards, storytelling layout, customer testimonials, booking or menu section."
    ),
    BOLD_PORTFOLIO(
        label = "Bold Brutalist",
        guidance = "High-energy asymmetric typography, bold border blocks, vibrant accent badges, interactive project filter tabs, sticky contact footer."
    )
}

data class StarterPrompt(
    val title: String,
    val preset: StylePreset,
    val prompt: String
)

object PromptCatalog {
    val starters = listOf(
        StarterPrompt(
            title = "AI SaaS Launch",
            preset = StylePreset.MODERN_SAAS,
            prompt = "A launch website for PulseFlow, an AI workflow automation tool, with an interactive ROI calculator, 3-tier pricing toggle (monthly/yearly), bento feature grid, and waitlist form."
        ),
        StarterPrompt(
            title = "Coffee Roastery",
            preset = StylePreset.WARM_ORGANIC,
            prompt = "An artisan specialty coffee roastery website called Ember & Bean with tasting notes cards, origin story, interactive brew guide tabs, and subscription box selector."
        ),
        StarterPrompt(
            title = "Designer Portfolio",
            preset = StylePreset.DARK_CYBER,
            prompt = "A personal portfolio website for Maya Lin, a product designer and creative technologist, with filterable case studies, skills showcase, and an interactive contact drawer."
        ),
        StarterPrompt(
            title = "Boutique Fitness",
            preset = StylePreset.MINIMAL_LIGHT,
            prompt = "A clean boutique pilates and wellness studio landing page called Forme Studio with class schedule filter, instructor profiles, and membership cards."
        ),
        StarterPrompt(
            title = "Indie Game Studio",
            preset = StylePreset.BOLD_PORTFOLIO,
            prompt = "A bold launch page for Starlight Foundry indie game studio showcasing their upcoming sci-fi adventure game, devlog timeline, press kit, and newsletter signup."
        )
    )
}
