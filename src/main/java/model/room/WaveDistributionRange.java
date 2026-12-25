package model.room;

public class WaveDistributionRange {

    private int fromWave;
    private int toWave;
    private Distribution distribution;

    public int getFromWave() {
        return fromWave;
    }

    public void setFromWave(int fromWave) {
        this.fromWave = fromWave;
    }

    public int getToWave() {
        return toWave;
    }

    public void setToWave(int toWave) {
        this.toWave = toWave;
    }

    public Distribution getDistribution() {
        return distribution;
    }

    public void setDistribution(Distribution distribution) {
        this.distribution = distribution;
    }

    public static class Distribution {

        private int easy;
        private int medium;
        private int hard;

        public int getEasy() {
            return easy;
        }

        public void setEasy(int easy) {
            this.easy = easy;
        }

        public int getMedium() {
            return medium;
        }

        public void setMedium(int medium) {
            this.medium = medium;
        }

        public int getHard() {
            return hard;
        }

        public void setHard(int hard) {
            this.hard = hard;
        }
    }
}