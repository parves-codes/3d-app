package com.example

import com.example.i18n.StudioLanguage
import com.example.i18n.stringsFor
import com.example.render.AnimationParams
import com.example.render.FacialAnimationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun english_and_bengali_strings_cover_all_9_animations() {
        val en = stringsFor(StudioLanguage.ENGLISH)
        val bn = stringsFor(StudioLanguage.BENGALI)
        assertEquals(9, FacialAnimationType.entries.size)
        for (type in FacialAnimationType.entries) {
            assertTrue(en.animationLabel(type).isNotBlank())
            assertTrue(bn.animationLabel(type).isNotBlank())
        }
        assertTrue(en.notLiveCameraBadge.contains("Not Live Camera"))
        assertTrue(bn.notLiveCameraBadge.contains("লাইভ ক্যামেরা নয়"))
    }

    @Test
    fun animation_params_default_to_smile_playing() {
        val defaults = AnimationParams()
        assertTrue(defaults.isPlaying)
        assertEquals(FacialAnimationType.SMILE, defaults.activeAnimation)
    }
}
