package com.alternative_studios.newswipe;

/**
 * Nothing 모드의 키음: 짧고 단단한 기계식 "틱" (Nothing 지침: "click, not swoosh · tick, not chime").
 * 세 겹을 섞어 만든다.
 * <ol>
 *   <li>타격: 0.5 ms 남짓 안에 사라지는 높은 잡음 (작은 스위치 접점이 닿는 순간)</li>
 *   <li>울림: 몇 ms 만에 사라지는 높은 감쇠 사인파 둘 (단단한 플라스틱 몸체의 짧은 공명)</li>
 *   <li>바닥: 1 ms 뒤 아주 작고 낮게 한 번 (끝까지 눌린 깊이)</li>
 * </ol>
 * 길이는 30 ms 안팎이라 빨리 칠 때도 소리가 겹쳐 뭉개지지 않는다. 높은 소리라 휴대폰 스피커에서도 또렷하다.
 * 악센트 말풍선은 래칫처럼 짧은 틱 두 번이다.
 */
final class NothingSound {
    private static final int RATE = 44100;

    private NothingSound() {
    }

    /** kind(SynthSound.KEY 등) 소리의 16비트 표본. */
    static short[] synth(int kind) {
        double[] buf;
        switch (kind) {
            case SynthSound.FUNCTION:   // 더 크고 낮은 스위치
                buf = new double[RATE * 34 / 1000];
                tick(buf, 0, 1, 1350, 2700, 0.0032, 0.9);
                break;
            case SynthSound.DELETE:     // 조금 높고 짧게
                buf = new double[RATE * 26 / 1000];
                tick(buf, 0, 1, 2250, 4100, 0.0020, 0.75);
                break;
            case SynthSound.ACCENT:     // 래칫: 짧은 틱 두 번
                buf = new double[RATE * 44 / 1000];
                tick(buf, 0, 0.75, 1900, 3600, 0.0018, 0.6);
                tick(buf, RATE * 14 / 1000, 1, 2100, 3900, 0.0022, 0.7);
                break;
            default:                    // 글자 키
                buf = new double[RATE * 30 / 1000];
                tick(buf, 0, 1, 1800, 3400, 0.0025, 0.8);
                break;
        }
        return finish(buf);
    }

    /**
     * 틱 한 번을 buf의 start 표본부터 더한다.
     *
     * @param gain  전체 세기
     * @param f1    주 울림의 높이 (Hz)
     * @param f2    위 울림의 높이 (Hz)
     * @param tau   주 울림이 사라지는 시간 상수 (s). 위 울림은 그 40%
     * @param click 타격 잡음의 세기
     */
    private static void tick(double[] buf, int start, double gain, double f1, double f2, double tau, double click) {
        java.util.Random rnd = new java.util.Random(57 + start);
        double hp = 0, prev = 0;
        for (int i = start; i < buf.length; i++) {
            double t = (double) (i - start) / RATE;
            // 타격: 고음만 남긴 잡음 (1극 고역 통과), 0.15 ms 만에 올라와 0.5 ms 남짓에 사라진다.
            double w = rnd.nextDouble() * 2 - 1;
            hp = 0.6 * (hp + w - prev);
            prev = w;
            double attack = Math.min(1, t / 0.00015);
            double hit = click * hp * attack * Math.exp(-t / 0.00055);
            // 울림: 높은 감쇠 사인파 둘 (위 울림은 더 빨리 사라진다).
            double ring = Math.exp(-t / tau) * Math.sin(2 * Math.PI * f1 * t)
                    + 0.45 * Math.exp(-t / (tau * 0.4)) * Math.sin(2 * Math.PI * f2 * t + 0.7);
            // 바닥: 1 ms 뒤 낮고 작게.
            double tb = t - 0.001, floor = 0;
            if (tb >= 0) floor = 0.22 * Math.exp(-tb / 0.004) * Math.sin(2 * Math.PI * (f1 * 0.42) * tb);
            buf[i] += gain * (hit + attack * ring + floor);
        }
    }

    /** 아주 높은 소리를 조금 깎고(약 10 kHz), 직류를 빼고, 끝 2 ms를 줄이고, 최대 0.9로 맞춰 16비트로. */
    private static short[] finish(double[] buf) {
        int n = buf.length;
        double a = 1 - Math.exp(-2 * Math.PI * 10000.0 / RATE), y = 0, dcIn = 0, dcOut = 0, peak = 0;
        int fade = RATE * 2 / 1000;
        for (int i = 0; i < n; i++) {
            y += a * (buf[i] - y);
            double d = y - dcIn + 0.995 * dcOut;   // 직류 막기
            dcIn = y;
            dcOut = d;
            buf[i] = d * Math.min(1, (double) (n - 1 - i) / fade);
            peak = Math.max(peak, Math.abs(buf[i]));
        }
        double gain = peak > 0 ? 0.9 * 32767 / peak : 0;
        short[] out = new short[n];
        for (int i = 0; i < n; i++) out[i] = (short) Math.round(buf[i] * gain);
        return out;
    }
}
