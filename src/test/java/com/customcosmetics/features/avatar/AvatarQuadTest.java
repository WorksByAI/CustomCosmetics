// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.avatar;

import com.customcosmetics.config.ConfigManager.AvatarPosition;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AvatarQuadTest {
    @Test void aboveKeepsTheOriginalSizeAndClearance() {
        assertEquals(new AvatarQuad(-7, -17, 7, -3), AvatarQuad.place(100, AvatarPosition.ABOVE, -35));
        assertEquals(new AvatarQuad(-14, -31, 14, -3), AvatarQuad.place(200, AvatarPosition.ABOVE, -91.5f));
    }

    @Test void sidePositionsMirrorAroundCenteredLabelsWithoutClippingEitherEdge() {
        for (int percent : new int[]{50, 100, 155, 200}) {
            for (float textLeft : new float[]{0f, -2f, -31.5f, -130f}) {
                var quad = AvatarQuad.place(percent, AvatarPosition.LEFT, textLeft);
                var right = AvatarQuad.place(percent, AvatarPosition.RIGHT, textLeft);
                float side = 14f * percent / 100;
                assertEquals(textLeft - 3f, quad.right(), 0.0001f);
                assertEquals(-textLeft + 3f, right.left(), 0.0001f);
                assertEquals(new AvatarQuad(-quad.right(), quad.top(), -quad.left(), quad.bottom()), right);
                assertEquals(4f, (quad.top() + quad.bottom()) / 2, 0.0001f);
                assertEquals(side, quad.right() - quad.left(), 0.0001f);
                assertEquals(side, quad.bottom() - quad.top(), 0.0001f);
            }
        }
    }
}
