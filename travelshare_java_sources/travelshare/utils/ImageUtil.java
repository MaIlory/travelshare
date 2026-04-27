package com.example.travelshare.utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;

import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class ImageUtil {
    
    public static final int MAX_IMAGE_WIDTH = 1920;
    public static final int MAX_IMAGE_HEIGHT = 1080;
    public static final int THUMBNAIL_SIZE = 400;
    public static final int JPEG_QUALITY = 85;

    public static byte[] compressImage(InputStream inputStream, int maxWidth, int maxHeight) throws IOException {
        if (inputStream == null) {
            throw new IOException("Input stream is null");
        }
        return compressImage(readAllBytes(inputStream), maxWidth, maxHeight);
    }

    public static byte[] compressImage(byte[] imageBytes, int maxWidth, int maxHeight) throws IOException {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new IOException("Image data is empty");
        }

        Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
        if (bitmap == null) {
            throw new IOException("Failed to decode image");
        }

        Bitmap orientedBitmap = rotateBitmapIfNeeded(bitmap, imageBytes);
        Bitmap resizedBitmap = resizeBitmap(orientedBitmap, maxWidth, maxHeight);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        resizedBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream);

        if (bitmap != orientedBitmap && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
        if (orientedBitmap != resizedBitmap && !orientedBitmap.isRecycled()) {
            orientedBitmap.recycle();
        }
        if (!resizedBitmap.isRecycled()) {
            resizedBitmap.recycle();
        }

        return outputStream.toByteArray();
    }

    public static byte[] createThumbnail(InputStream inputStream) throws IOException {
        return compressImage(inputStream, THUMBNAIL_SIZE, THUMBNAIL_SIZE);
    }

    public static byte[] createThumbnail(byte[] imageBytes) throws IOException {
        return compressImage(imageBytes, THUMBNAIL_SIZE, THUMBNAIL_SIZE);
    }

    private static Bitmap resizeBitmap(Bitmap bitmap, int maxWidth, int maxHeight) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        if (width <= maxWidth && height <= maxHeight) {
            return bitmap;
        }

        float ratio = Math.min(
            (float) maxWidth / width,
            (float) maxHeight / height
        );

        int newWidth = Math.round(width * ratio);
        int newHeight = Math.round(height * ratio);

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true);
    }

    private static Bitmap rotateBitmapIfNeeded(Bitmap bitmap, byte[] imageBytes) {
        try {
            ExifInterface exif = new ExifInterface(new ByteArrayInputStream(imageBytes));
            int orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            );

            int rotation = 0;
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    rotation = 90;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    rotation = 180;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    rotation = 270;
                    break;
            }

            if (rotation != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(rotation);
                return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return bitmap;
    }

    private static byte[] readAllBytes(InputStream inputStream) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = inputStream.read(buffer)) != -1) {
            outputStream.write(buffer, 0, bytesRead);
        }
        return outputStream.toByteArray();
    }
}
