/*
 * Copyright 2026 Diyan Shah
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.project.expenseapp

import androidx.compose.ui.graphics.Color
import app.project.expenseapp.ui.theme.Palette
import app.project.expenseapp.ui.theme.contrastRatio
import app.project.expenseapp.ui.theme.readableOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    @Test
    fun blackOnWhiteIs21() {
        assertEquals(21f, contrastRatio(Color.Black, Color.White), 0.1f)
    }

    @Test
    fun accentsBecomeReadableOnPaper() {
        for (c in listOf(Palette.Amber, Palette.Mint, Palette.Tangerine, Palette.Pink, Palette.Sky, Palette.Lime)) {
            assertTrue(contrastRatio(readableOn(c, Palette.Paper), Palette.Paper) >= 4.5f)
        }
    }

    @Test
    fun alreadyReadableColourIsUnchanged() {
        assertEquals(Palette.Mint, readableOn(Palette.Mint, Palette.Charcoal))
    }
}
