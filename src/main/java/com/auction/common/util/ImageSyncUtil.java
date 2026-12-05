package com.auction.common.util;

import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class ImageSyncUtil {
    private static final Map<String, Image> IMAGE_CACHE = new ConcurrentHashMap<>();
    private static final Gson GSON = new Gson();
    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // Giới hạn 5MB
    private static final String TARGET_PATH_KEY = "targetImagePath";

    public static String encodeFileToBase64(File file) throws IOException {
        if (file == null || !file.exists()) {
            throw new IOException("File ảnh không tồn tại.");
        }
        if (file.length() > MAX_FILE_SIZE_BYTES) {
            throw new IOException("Dung lượng ảnh vượt quá 5MB. Vui lòng chọn ảnh nhẹ hơn.");
        }
        byte[] bytes = Files.readAllBytes(file.toPath());
        return Base64.getEncoder().encodeToString(bytes);
    }

    public static String getFileExtension(File file) {
        if (file == null) return "png";
        String name = file.getName();
        int dotIndex = name.lastIndexOf('.');
        if (dotIndex > 0 && dotIndex < name.length() - 1) {
            return name.substring(dotIndex + 1).toLowerCase();
        }
        return "png";
    }

    public static void loadIntoImageView(String imagePath, ImageView imageView) {
        if (imageView == null) return;
        imageView.getProperties().put(TARGET_PATH_KEY, imagePath);

        if (imagePath == null || imagePath.isBlank()) {
            imageView.setImage(null);
            return;
        }

        loadImageAsync(imagePath, img -> {
            Object currentTarget = imageView.getProperties().get(TARGET_PATH_KEY);
            if (Objects.equals(imagePath, currentTarget)) {
                imageView.setImage(img);
            }
        });
    }

    public static void loadImageAsync(String imagePath, Consumer<Image> onLoaded) {
        if (imagePath == null || imagePath.isBlank()) {
            Platform.runLater(() -> onLoaded.accept(null));
            return;
        }

        Image cached = IMAGE_CACHE.get(imagePath);
        if (cached != null && !cached.isError()) {
            Platform.runLater(() -> onLoaded.accept(cached));
            return;
        }

        if (imagePath.startsWith("file:") || imagePath.startsWith("http://") || imagePath.startsWith("https://")) {
            try {
                Image img = new Image(imagePath, false);
                if (!img.isError()) {
                    IMAGE_CACHE.put(imagePath, img);
                    Platform.runLater(() -> onLoaded.accept(img));
                } else {
                    Platform.runLater(() -> onLoaded.accept(null));
                }
            } catch (Exception e) {
                Platform.runLater(() -> onLoaded.accept(null));
            }
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject reqPayload = new JsonObject();
                reqPayload.addProperty("imagePath", imagePath);

                ApiResponse res = ApiClient.getInstance().request(
                        new ApiRequest("GET_IMAGE", GSON.toJson(reqPayload))
                );

                if (res != null && res.isSuccess() && res.getData() != null && !res.getData().isBlank()) {
                    JsonObject dataObj = GSON.fromJson(res.getData(), JsonObject.class);
                    if (dataObj != null && dataObj.has("base64")) {
                        String base64 = dataObj.get("base64").getAsString();
                        byte[] bytes = Base64.getDecoder().decode(base64);
                        Image img = new Image(new ByteArrayInputStream(bytes));
                        if (!img.isError()) {
                            IMAGE_CACHE.put(imagePath, img);
                            Platform.runLater(() -> onLoaded.accept(img));
                            return;
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("[ImageSyncUtil] Lỗi tải ảnh từ server (" + imagePath + "): " + e.getMessage());
            }
            Platform.runLater(() -> onLoaded.accept(null));
        });
    }
}