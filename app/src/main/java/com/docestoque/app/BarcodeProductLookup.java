package com.docestoque.app;

import android.content.Context;
import android.net.Uri;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

public final class BarcodeProductLookup {
    private static final Pattern GTIN_PATTERN = Pattern.compile("[0-9]{8,14}");
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;
    private static final int MAX_IMAGE_BYTES = 3 * 1024 * 1024;

    public static final class Result {
        private final String name;
        private final String description;
        private final String category;
        private final String imagePath;
        private final String source;

        private Result(String name, String description, String category,
                       String imagePath, String source) {
            this.name = name;
            this.description = description;
            this.category = category;
            this.imagePath = imagePath;
            this.source = source;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public String getCategory() {
            return category;
        }

        public String getImagePath() {
            return imagePath;
        }

        public String getSource() {
            return source;
        }
    }

    private BarcodeProductLookup() {
    }

    public static boolean canLookup(String barcode) {
        return barcode != null && GTIN_PATTERN.matcher(barcode.trim()).matches();
    }

    public static Result lookup(Context context, String barcode) throws IOException {
        if (!canLookup(barcode)) {
            return null;
        }

        IOException lastFailure = null;
        String[] hosts = {
                "world.openfoodfacts.org",
                "world.openproductsfacts.org",
                "world.openbeautyfacts.org",
                "world.openpetfoodfacts.org"
        };
        String[] sourceNames = {
                "Open Food Facts",
                "Open Products Facts",
                "Open Beauty Facts",
                "Open Pet Food Facts"
        };
        for (int i = 0; i < hosts.length; i++) {
            try {
                JSONObject product = requestProduct(hosts[i], barcode.trim());
                if (product == null) {
                    continue;
                }
                String name = firstNonEmpty(product.optString("product_name"),
                        product.optString("product_name_en"),
                        product.optString("generic_name"),
                        product.optString("generic_name_en"),
                        product.optString("brands"));
                String brand = product.optString("brands").trim();
                String description = joinDescription(
                        brand.equalsIgnoreCase(name) ? "" : brand,
                        product.optString("generic_name"),
                        product.optString("generic_name_en"),
                        product.optString("quantity"),
                        product.optString("packaging"),
                        product.optString("origins"),
                        product.optString("labels"));
                String category = firstCategory(product.optString("categories"));
                String imagePath = downloadImage(context, barcode.trim(),
                        firstNonEmpty(product.optString("image_front_url"), product.optString("image_url")));
                if (name.isEmpty() && description.isEmpty() && category.isEmpty()
                        && imagePath == null) {
                    continue;
                }
                return new Result(name, description, category, imagePath, sourceNames[i]);
            } catch (IOException exception) {
                lastFailure = exception;
            }
        }
        if (lastFailure != null) {
            throw lastFailure;
        }
        return null;
    }

    private static JSONObject requestProduct(String host, String barcode) throws IOException {
        String fields = "product_name,product_name_en,brands,generic_name,generic_name_en,"
                + "quantity,categories,packaging,origins,labels,image_front_url,image_url";
        URL url = new URL("https://" + host + "/api/v2/product/" + barcode + ".json?fields=" + fields);
        HttpURLConnection connection = openConnection(url);
        try {
            int responseCode = connection.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                return null;
            }
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("Consulta do produto retornou HTTP " + responseCode);
            }
            byte[] response;
            try (InputStream input = connection.getInputStream()) {
                response = readBounded(input, MAX_RESPONSE_BYTES);
            }
            JSONObject json = new JSONObject(new String(response, java.nio.charset.StandardCharsets.UTF_8));
            if (json.optInt("status", 0) != 1) {
                return null;
            }
            return json.optJSONObject("product");
        } catch (org.json.JSONException exception) {
            throw new IOException("Resposta inválida ao consultar o código", exception);
        } finally {
            connection.disconnect();
        }
    }

    private static String downloadImage(Context context, String barcode, String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            return null;
        }
        HttpURLConnection connection = null;
        try {
            URL url = new URL(imageUrl);
            String host = url.getHost().toLowerCase(java.util.Locale.ROOT);
            if (!"https".equals(url.getProtocol())
                    || !(isAllowedImageHost(host, "openfoodfacts.org")
                    || isAllowedImageHost(host, "openproductsfacts.org")
                    || isAllowedImageHost(host, "openbeautyfacts.org")
                    || isAllowedImageHost(host, "openpetfoodfacts.org"))) {
                return null;
            }
            connection = openConnection(url);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK
                    || connection.getContentLengthLong() > MAX_IMAGE_BYTES) {
                return null;
            }
            byte[] image;
            try (InputStream input = connection.getInputStream()) {
                image = readBounded(input, MAX_IMAGE_BYTES);
            }
            File directory = new File(context.getFilesDir(), "product_images");
            if (!directory.exists() && !directory.mkdirs()) {
                return null;
            }
            File file = new File(directory, barcode + ".jpg");
            try (FileOutputStream output = new FileOutputStream(file)) {
                output.write(image);
            }
            return Uri.fromFile(file).toString();
        } catch (IOException exception) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static HttpURLConnection openConnection(URL url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent",
                "EstoquePlus/1.0 (Android; product lookup)");
        connection.setRequestProperty("Accept", "application/json,image/*");
        return connection;
    }

    private static boolean isAllowedImageHost(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    private static byte[] readBounded(InputStream input, int maxBytes) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > maxBytes) {
                throw new IOException("Resposta excede o limite permitido");
            }
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    private static String firstCategory(String categories) {
        if (categories == null || categories.trim().isEmpty()) {
            return "";
        }
        String[] values = categories.split(",");
        for (String value : values) {
            String category = value.trim();
            if (!category.isEmpty()) {
                return category;
            }
        }
        return "";
    }

    private static String firstNonEmpty(String first, String second) {
        if (first != null && !first.trim().isEmpty()) {
            return first.trim();
        }
        return second == null ? "" : second.trim();
    }

    private static String firstNonEmpty(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return "";
    }

    private static String joinDescription(String... values) {
        StringBuilder description = new StringBuilder();
        Set<String> addedParts = new HashSet<>();
        for (String value : values) {
            String part = value == null ? "" : value.trim();
            if (!part.isEmpty() && addedParts.add(part.toLowerCase(java.util.Locale.ROOT))) {
                if (description.length() > 0) {
                    description.append(" • ");
                }
                description.append(part);
            }
        }
        return description.toString();
    }
}
