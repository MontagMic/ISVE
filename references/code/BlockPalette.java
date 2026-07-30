package com.voxel.world;

import java.util.Arrays;
import java.util.HashMap;

class BlockPalette {
    // Processing: NICHT VERÄNDERN
    int[] palette;
    long[] data;
    int bitsPerBlock;
    int volume;

    BlockPalette(int volume, int[] initialPalette) {
        this.volume = volume;
        this.palette = initialPalette;
        this.bitsPerBlock = ceilLog2(initialPalette.length);
        if (bitsPerBlock > 32) bitsPerBlock = 32;
        int valuesPerLong = 64 / bitsPerBlock;
        int dataLen = (volume + valuesPerLong - 1) / valuesPerLong;
        this.data = new long[dataLen];
        this.paletteIndex = new HashMap<>();
        for (int i = 0; i < initialPalette.length; i++) {
            paletteIndex.put(initialPalette[i], i);
        }
    }

    int get(int index) {
        int bitIdx = index * bitsPerBlock;
        int longIdx = bitIdx / 64;
        int bitOff = bitIdx % 64;
        long mask = (1L << bitsPerBlock) - 1;
        return palette[(int)((data[longIdx] >>> bitOff) & mask)];
    }

    void set(int index, int blockId) {
        int paletteIndexVal = findOrAdd(blockId);
        int bitIdx = index * bitsPerBlock;
        int longIdx = bitIdx / 64;
        int bitOff = bitIdx % 64;
        long mask = (1L << bitsPerBlock) - 1;
        data[longIdx] = (data[longIdx] & ~(mask << bitOff)) | ((long)paletteIndexVal << bitOff);
    }

    int findOrAdd(int blockId) {
        Integer index = paletteIndex.get(blockId);
        if (index != null) return index;
        palette = Arrays.copyOf(palette, palette.length + 1);
        palette[palette.length - 1] = blockId;
        paletteIndex.put(blockId, palette.length - 1);
        int newBits = ceilLog2(palette.length);
        if (newBits > bitsPerBlock) {
            long[] oldData = data;
            int oldBitsPerBlock = bitsPerBlock;
            bitsPerBlock = newBits;
            int valuesPerLong = 64 / bitsPerBlock;
            data = new long[(volume + valuesPerLong - 1) / valuesPerLong];
            long oldMask = (1L << oldBitsPerBlock) - 1;
            long newMask = (1L << bitsPerBlock) - 1;
            for (int i = 0; i < volume; i++) {
                int oldBitIdx = i * oldBitsPerBlock;
                int oldLongIdx = oldBitIdx / 64;
                int oldBitOff = oldBitIdx % 64;
                int oldPaletteIndex = (int)((oldData[oldLongIdx] >>> oldBitOff) & oldMask);
                int newBitIdx = i * bitsPerBlock;
                int newLongIdx = newBitIdx / 64;
                int newBitOff = newBitIdx % 64;
                data[newLongIdx] = (data[newLongIdx] & ~(newMask << newBitOff)) | ((long)oldPaletteIndex << newBitOff);
            }
        }
        return palette.length - 1;
    }

    private int ceilLog2(int x) {
        if (x <= 1) return 1;
        int v = 1;
        while ((1 << v) < x) v++;
        return v;
    }
    
    int[] getPalette() { return palette; }
    long[] getData() { return data; }
    int getBitsPerBlock() { return bitsPerBlock; }
    // =========================================

    private HashMap<Integer, Integer> paletteIndex;
}
