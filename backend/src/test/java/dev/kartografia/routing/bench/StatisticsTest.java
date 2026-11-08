package dev.kartografia.routing.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class StatisticsTest {

    @Test
    void medianOfOddCountIsTheMiddleValueRegardlessOfOrder() {
        assertThat(Statistics.median(new double[] {3, 1, 2})).isEqualTo(2.0);
    }

    @Test
    void medianOfEvenCountIsTheMeanOfTheTwoMiddleValues() {
        assertThat(Statistics.median(new double[] {4, 1, 3, 2})).isEqualTo(2.5);
    }

    @Test
    void medianOfOneValueIsThatValue() {
        assertThat(Statistics.median(new double[] {7})).isEqualTo(7.0);
    }

    @Test
    void percentileUsesNearestRank() {
        double[] oneToTwenty = new double[20];
        for (int i = 0; i < 20; i++) oneToTwenty[i] = 20 - i; // unsorted on purpose
        // rank = ceil(0.95 * 20) = 19, so the 19th smallest value
        assertThat(Statistics.percentile(oneToTwenty, 95)).isEqualTo(19.0);
        // rank = ceil(0.5 * 20) = 10
        assertThat(Statistics.percentile(oneToTwenty, 50)).isEqualTo(10.0);
        assertThat(Statistics.percentile(oneToTwenty, 100)).isEqualTo(20.0);
        assertThat(Statistics.percentile(oneToTwenty, 0)).isEqualTo(1.0);
    }

    @Test
    void percentileOfOneValueIsThatValue() {
        assertThat(Statistics.percentile(new double[] {7}, 95)).isEqualTo(7.0);
    }

    @Test
    void meanIsTheArithmeticMean() {
        assertThat(Statistics.mean(new double[] {1, 2, 6})).isEqualTo(3.0);
    }

    @Test
    void inputIsNotModified() {
        double[] values = {3, 1, 2};
        Statistics.median(values);
        Statistics.percentile(values, 95);
        assertThat(values).containsExactly(3, 1, 2);
    }

    @Test
    void emptyInputIsRejected() {
        assertThatThrownBy(() -> Statistics.median(new double[0])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Statistics.percentile(new double[0], 95)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Statistics.mean(new double[0])).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void percentileOutsideZeroToHundredIsRejected() {
        assertThatThrownBy(() -> Statistics.percentile(new double[] {1}, 101)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Statistics.percentile(new double[] {1}, -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
