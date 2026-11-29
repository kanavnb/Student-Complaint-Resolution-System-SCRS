package kg.alatoo.scrs.entity;

import org.junit.jupiter.api.Test;

import static kg.alatoo.scrs.entity.ComplaintStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class ComplaintStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertThat(NEW.canTransitionTo(ASSIGNED)).isTrue();
        assertThat(ASSIGNED.canTransitionTo(IN_PROGRESS)).isTrue();
        assertThat(IN_PROGRESS.canTransitionTo(RESOLUTION_ANNOUNCED)).isTrue();
        assertThat(RESOLUTION_ANNOUNCED.canTransitionTo(CONFIRMED_BY_STUDENT)).isTrue();
        assertThat(CONFIRMED_BY_STUDENT.canTransitionTo(CLOSED)).isTrue();
    }

    @Test
    void rejectedResolutionGoesBackToWork() {
        assertThat(RESOLUTION_ANNOUNCED.canTransitionTo(IN_PROGRESS)).isTrue();
    }

    @Test
    void stepsCannotBeSkipped() {
        assertThat(NEW.canTransitionTo(RESOLUTION_ANNOUNCED)).isFalse();
        assertThat(ASSIGNED.canTransitionTo(CONFIRMED_BY_STUDENT)).isFalse();
        assertThat(IN_PROGRESS.canTransitionTo(CONFIRMED_BY_STUDENT)).isFalse();
    }

    @Test
    void closedIsFinal() {
        for (ComplaintStatus s : values()) {
            assertThat(CLOSED.canTransitionTo(s)).isFalse();
        }
    }
}
