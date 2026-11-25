package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AdminPropertiesTest {

    @Test
    void 둘_다_비면_꺼진_상태다() {
        assertThat(new AdminProperties(null, null).enabled()).isFalse();
        assertThat(new AdminProperties("", "").enabled()).isFalse();
        assertThat(new AdminProperties("  ", " ").enabled()).isFalse();
    }

    @Test
    void 둘_다_있으면_켜진_상태다() {
        AdminProperties properties = new AdminProperties("dodamadmin", "admin-pass1");

        assertThat(properties.enabled()).isTrue();
        assertThat(properties.loginId()).isEqualTo("dodamadmin");
        assertThat(properties.password()).isEqualTo("admin-pass1");
    }

    @Test
    void 하나만_있으면_서버를_띄우지_않는다() {
        assertThatThrownBy(() -> new AdminProperties("dodamadmin", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_LOGIN_ID")
                .hasMessageContaining("ADMIN_PASSWORD");
        assertThatThrownBy(() -> new AdminProperties(null, "admin-pass1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_LOGIN_ID")
                .hasMessageContaining("ADMIN_PASSWORD");
    }

    @Test
    void 아이디_형식이_틀리면_거부한다() {
        assertThatThrownBy(() -> new AdminProperties("Admin1", "admin-pass1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_LOGIN_ID");
    }

    @Test
    void 비밀번호_형식이_틀리면_거부하고_메시지에_원문이_없다() {
        assertThatThrownBy(() -> new AdminProperties("dodamadmin", "short1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD")
                .message().doesNotContain("short1");
    }

    @Test
    void toString에_비밀번호가_나오지_않는다() {
        String text = new AdminProperties("dodamadmin", "admin-pass1").toString();

        assertThat(text).contains("dodamadmin").doesNotContain("admin-pass1");
    }
}
