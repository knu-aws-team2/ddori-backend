package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class EasyMessageTest {

    @Test
    void 문장과_단어의_앞뒤_공백을_없애고_안쪽_공백은_하나로_줄인다() {
        EasyMessage raw = new EasyMessage("  땅이\n흔들려요.  ",
                List.of(new Term(" 낙하물 ", " 위에서  떨어지는 물건 ")));

        assertThat(raw.normalized()).isEqualTo(
                new EasyMessage("땅이 흔들려요.", List.of(new Term("낙하물", "위에서 떨어지는 물건"))));
    }
}
