package dev.proxvoice;

/** IMA ADPCM: 320 samples (20 ms at 16 kHz) become 163 bytes. */
public final class Adpcm {
    public static final int SAMPLES = 320;
    public static final int BYTES = 3 + SAMPLES / 2;
    private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8};
    private static final int[] STEP = {7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,130,143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,1060,1166,1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,5894,6484,7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,27086,29794,32767};

    public static byte[] encode(short[] pcm) {
        byte[] out = new byte[BYTES];
        int pred = pcm[0];
        int index = 0;
        // start the step size near the size of the first jumps
        while (index < 88 && STEP[index] < Math.abs(pcm[1] - pcm[0])) index++;
        out[0] = (byte) (pred >> 8);
        out[1] = (byte) pred;
        out[2] = (byte) index;
        for (int i = 0; i < SAMPLES; i++) {
            int step = STEP[index];
            int diff = pcm[i] - pred;
            int code = 0;
            if (diff < 0) { code = 8; diff = -diff; }
            code |= Math.min(7, diff * 4 / step);
            pred = next(pred, step, code);
            index = Math.clamp(index + INDEX[code & 7], 0, 88);
            out[3 + i / 2] |= (byte) (code << ((i & 1) * 4));
        }
        return out;
    }

    public static short[] decode(byte[] in) {
        short[] pcm = new short[SAMPLES];
        if (in.length != BYTES) return pcm;
        int pred = (short) (((in[0] & 255) << 8) | (in[1] & 255));
        int index = Math.clamp(in[2], 0, 88);
        for (int i = 0; i < SAMPLES; i++) {
            int code = (in[3 + i / 2] >> ((i & 1) * 4)) & 15;
            pred = next(pred, STEP[index], code);
            index = Math.clamp(index + INDEX[code & 7], 0, 88);
            pcm[i] = (short) pred;
        }
        return pcm;
    }

    private static int next(int pred, int step, int code) {
        int delta = (step >> 3) + ((code & 4) != 0 ? step : 0) + ((code & 2) != 0 ? step >> 1 : 0) + ((code & 1) != 0 ? step >> 2 : 0);
        return Math.clamp(pred + ((code & 8) != 0 ? -delta : delta), -32768, 32767);
    }

    public static double loudness(short[] pcm) {
        double sum = 0;
        for (short s : pcm) sum += (double) s * s;
        return Math.sqrt(sum / pcm.length);
    }
}
