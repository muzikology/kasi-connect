package za.co.kasiconnect.media;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Reads only the JPEG EXIF orientation, so photos stay upright after metadata is removed. */
final class ExifOrientation {

    private static final int ORIENTATION_TAG = 0x0112;

    private ExifOrientation() {
    }

    static int of(byte[] file) {
        try {
            ByteBuffer data = ByteBuffer.wrap(file);
            if (data.getShort(0) != (short) 0xFFD8) {
                return 1;
            }
            int offset = 2;
            while (offset + 4 < file.length) {
                int marker = data.getShort(offset) & 0xFFFF;
                int length = data.getShort(offset + 2) & 0xFFFF;
                if (marker == 0xFFE1 && data.getInt(offset + 4) == 0x45786966) {
                    return read(data, offset + 10);
                }
                if ((marker & 0xFF00) != 0xFF00 || marker == 0xFFDA) {
                    break;
                }
                offset += 2 + length;
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            return 1;
        }
        return 1;
    }

    private static int read(ByteBuffer data, int tiff) {
        ByteBuffer view = data.duplicate()
                .order(data.getShort(tiff) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int directory = tiff + view.getInt(tiff + 4);
        int entries = view.getShort(directory) & 0xFFFF;
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + i * 12;
            if ((view.getShort(entry) & 0xFFFF) == ORIENTATION_TAG) {
                return view.getShort(entry + 8);
            }
        }
        return 1;
    }
}
