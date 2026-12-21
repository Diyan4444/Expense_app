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

package app.project.expenseapp.ui.theme

/** Screen width the layouts were designed on (the Pixel emulator), in dp. */
const val DESIGN_WIDTH_DP = 411f
/** Never shrink below this, so a 52dp tap area stays at least 48dp on screen. */
private const val MIN_UI_SCALE = 0.92f
private const val MAX_UI_SCALE = 1.12f

/**
 * How much to scale the whole interface so every phone shows the same layout as the design:
 * a 384dp-wide phone draws everything at 384/411 of the size (never below 92%, so tap areas stay big enough), a 440dp one slightly bigger.
 * Tablets and large screens (600dp+) are left as they are. Pure, so it can be unit-tested.
 */
fun uiScaleFor(smallestWidthDp: Int): Float =
    if (smallestWidthDp <= 0 || smallestWidthDp >= 600) 1f
    else (smallestWidthDp / DESIGN_WIDTH_DP).coerceIn(MIN_UI_SCALE, MAX_UI_SCALE)
