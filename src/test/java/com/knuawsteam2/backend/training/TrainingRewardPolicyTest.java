package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TrainingRewardPolicyTest {

    @Test
    void 처음에_틀린_문제_수에_따라_차등_포인트를_계산한다() {
        assertThat(TrainingRewardPolicy.calculatePoints(0)).isEqualTo(15);
        assertThat(TrainingRewardPolicy.calculatePoints(1)).isEqualTo(10);
        assertThat(TrainingRewardPolicy.calculatePoints(2)).isEqualTo(8);
        assertThat(TrainingRewardPolicy.calculatePoints(4)).isEqualTo(8);
    }

    @Test
    void 총_포인트_30P마다_레벨이_오르고_성장형_칭호가_붙는다() {
        assertThat(TrainingRewardPolicy.calculateLevel(0)).isEqualTo(new TrainingLevel(1, "새싹 대원"));
        assertThat(TrainingRewardPolicy.calculateLevel(29)).isEqualTo(new TrainingLevel(1, "새싹 대원"));
        assertThat(TrainingRewardPolicy.calculateLevel(30)).isEqualTo(new TrainingLevel(2, "꼬마 대원"));
        assertThat(TrainingRewardPolicy.calculateLevel(59)).isEqualTo(new TrainingLevel(2, "꼬마 대원"));
        assertThat(TrainingRewardPolicy.calculateLevel(60)).isEqualTo(new TrainingLevel(3, "용감한 대원"));
        assertThat(TrainingRewardPolicy.calculateLevel(90)).isEqualTo(new TrainingLevel(4, "든든한 대원"));
        assertThat(TrainingRewardPolicy.calculateLevel(120)).isEqualTo(new TrainingLevel(5, "안전 지킴이"));
        assertThat(TrainingRewardPolicy.calculateLevel(150)).isEqualTo(new TrainingLevel(6, "안전 지킴이"));
    }
}
