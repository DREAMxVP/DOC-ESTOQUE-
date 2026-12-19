package com.docestoque.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;

import com.docestoque.app.core.ProductBarcodeRules;
import com.docestoque.app.core.StockAdjustmentRules;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "doc_estoque.db";
    private static final int DATABASE_VERSION = 6;

    public static final String TABLE_PRODUCTS = "products";
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_DESCRIPTION = "description";
    public static final String COLUMN_LOCATION = "location";
    public static final String COLUMN_QUANTITY = "quantity";
    public static final String COLUMN_COST_PRICE = "cost_price";
    public static final String COLUMN_SALE_PRICE = "sale_price";
    public static final String COLUMN_IMAGE_PATH = "image_path";
    public static final String COLUMN_BARCODE = "barcode";
    public static final String COLUMN_CATEGORY = "category";
    public static final String COLUMN_ACTIVE = "active";
    public static final String COLUMN_MINIMUM_STOCK = "minimum_stock";
    public static final String TABLE_MOVEMENTS = "stock_movements";
    public static final String COLUMN_MOVEMENT_ID = "id";
    public static final String COLUMN_MOVEMENT_PRODUCT_ID = "product_id";
    public static final String COLUMN_MOVEMENT_TYPE = "type";
    public static final String COLUMN_MOVEMENT_QUANTITY = "quantity";
    public static final String COLUMN_MOVEMENT_CREATED_AT = "created_at";
    public static final String COLUMN_MOVEMENT_REASON = "reason";
    public static final String COLUMN_MOVEMENT_STOCK_BEFORE = "stock_before";
    public static final String COLUMN_MOVEMENT_STOCK_AFTER = "stock_after";
    public static final String COLUMN_MOVEMENT_BARCODE = "barcode";

    public enum StockAdjustmentStatus {
        UPDATED,
        PRODUCT_NOT_FOUND,
        INSUFFICIENT_STOCK,
        INVALID_QUANTITY
    }

    public static final class StockAdjustment {
        private final StockAdjustmentStatus status;
        private final Product product;
        private final int stockBefore;
        private final int stockAfter;

        private StockAdjustment(StockAdjustmentStatus status, Product product,
                                int stockBefore, int stockAfter) {
            this.status = status;
            this.product = product;
            this.stockBefore = stockBefore;
            this.stockAfter = stockAfter;
        }

        public StockAdjustmentStatus getStatus() {
            return status;
        }

        public Product getProduct() {
            return product;
        }

        public int getStockBefore() {
            return stockBefore;
        }

        public int getStockAfter() {
            return stockAfter;
        }
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String CREATE_PRODUCTS_TABLE = "CREATE TABLE " + TABLE_PRODUCTS + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_NAME + " TEXT, "
                + COLUMN_DESCRIPTION + " TEXT, "
                + COLUMN_LOCATION + " TEXT, "
                + COLUMN_QUANTITY + " INTEGER, "
                + COLUMN_COST_PRICE + " REAL, "
                + COLUMN_SALE_PRICE + " REAL, "
                + COLUMN_IMAGE_PATH + " TEXT, "
                + COLUMN_BARCODE + " TEXT, "
                + COLUMN_CATEGORY + " TEXT, "
                + COLUMN_ACTIVE + " INTEGER NOT NULL DEFAULT 1, "
                + COLUMN_MINIMUM_STOCK + " INTEGER NOT NULL DEFAULT 0"
                + ")";
        db.execSQL(CREATE_PRODUCTS_TABLE);
        createProductBarcodeIndex(db);
        createMovementsTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COLUMN_LOCATION + " TEXT");
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COLUMN_ACTIVE + " INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COLUMN_MINIMUM_STOCK + " INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 4) {
            createMovementsTable(db);
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COLUMN_BARCODE + " TEXT");
            createProductBarcodeIndex(db);
        }
        if (oldVersion < 6) {
            addColumnIfMissing(db, TABLE_PRODUCTS, COLUMN_CATEGORY,
                    "ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COLUMN_CATEGORY + " TEXT");
            addColumnIfMissing(db, TABLE_MOVEMENTS, COLUMN_MOVEMENT_REASON,
                    "ALTER TABLE " + TABLE_MOVEMENTS + " ADD COLUMN " + COLUMN_MOVEMENT_REASON + " TEXT");
            addColumnIfMissing(db, TABLE_MOVEMENTS, COLUMN_MOVEMENT_STOCK_BEFORE,
                    "ALTER TABLE " + TABLE_MOVEMENTS + " ADD COLUMN " + COLUMN_MOVEMENT_STOCK_BEFORE + " INTEGER");
            addColumnIfMissing(db, TABLE_MOVEMENTS, COLUMN_MOVEMENT_STOCK_AFTER,
                    "ALTER TABLE " + TABLE_MOVEMENTS + " ADD COLUMN " + COLUMN_MOVEMENT_STOCK_AFTER + " INTEGER");
            addColumnIfMissing(db, TABLE_MOVEMENTS, COLUMN_MOVEMENT_BARCODE,
                    "ALTER TABLE " + TABLE_MOVEMENTS + " ADD COLUMN " + COLUMN_MOVEMENT_BARCODE + " TEXT");
        }
    }

    private void addColumnIfMissing(SQLiteDatabase db, String table, String column, String statement) {
        Cursor cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null);
        try {
            while (cursor.moveToNext()) {
                if (column.equals(cursor.getString(cursor.getColumnIndexOrThrow("name")))) {
                    return;
                }
            }
        } finally {
            cursor.close();
        }
        db.execSQL(statement);
    }

    private void createProductBarcodeIndex(SQLiteDatabase db) {
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_products_barcode ON "
                + TABLE_PRODUCTS + "(" + COLUMN_BARCODE + ") WHERE "
                + COLUMN_BARCODE + " IS NOT NULL AND " + COLUMN_BARCODE + " != ''");
    }

    private void createMovementsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_MOVEMENTS + " ("
                + COLUMN_MOVEMENT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_MOVEMENT_PRODUCT_ID + " INTEGER NOT NULL, "
                + COLUMN_MOVEMENT_TYPE + " TEXT NOT NULL, "
                + COLUMN_MOVEMENT_QUANTITY + " INTEGER NOT NULL, "
                + COLUMN_MOVEMENT_CREATED_AT + " INTEGER NOT NULL, "
                + COLUMN_MOVEMENT_REASON + " TEXT, "
                + COLUMN_MOVEMENT_STOCK_BEFORE + " INTEGER, "
                + COLUMN_MOVEMENT_STOCK_AFTER + " INTEGER, "
                + COLUMN_MOVEMENT_BARCODE + " TEXT"
                + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_movements_product ON "
                + TABLE_MOVEMENTS + "(" + COLUMN_MOVEMENT_PRODUCT_ID + ")");
    }

    public long insertProduct(Product product) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_NAME, product.getName());
        values.put(COLUMN_DESCRIPTION, product.getDescription());
        values.put(COLUMN_LOCATION, product.getLocation());
        values.put(COLUMN_QUANTITY, product.getQuantity());
        values.put(COLUMN_COST_PRICE, product.getCostPrice());
        values.put(COLUMN_SALE_PRICE, product.getSalePrice());
        values.put(COLUMN_IMAGE_PATH, product.getImagePath());
        putBarcode(values, product.getBarcode());
        values.put(COLUMN_CATEGORY, product.getCategory());
        values.put(COLUMN_ACTIVE, product.isActive() ? 1 : 0);
        values.put(COLUMN_MINIMUM_STOCK, product.getMinimumStock());

        db.beginTransaction();
        try {
            long id = db.insert(TABLE_PRODUCTS, null, values);
            if (id == -1) {
                return -1;
            }
            if (product.getQuantity() > 0) {
                addMovement(db, id, "IN", product.getQuantity(), "INITIAL_STOCK",
                        0, product.getQuantity(), product.getBarcode());
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
            db.close();
        }
    }

    public int updateProduct(Product product) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_NAME, product.getName());
        values.put(COLUMN_DESCRIPTION, product.getDescription());
        values.put(COLUMN_LOCATION, product.getLocation());
        values.put(COLUMN_QUANTITY, product.getQuantity());
        values.put(COLUMN_COST_PRICE, product.getCostPrice());
        values.put(COLUMN_SALE_PRICE, product.getSalePrice());
        values.put(COLUMN_IMAGE_PATH, product.getImagePath());
        putBarcode(values, product.getBarcode());
        values.put(COLUMN_CATEGORY, product.getCategory());
        values.put(COLUMN_ACTIVE, product.isActive() ? 1 : 0);
        values.put(COLUMN_MINIMUM_STOCK, product.getMinimumStock());

        db.beginTransaction();
        try {
            int previousQuantity = getQuantity(db, product.getId());
            int result = db.update(TABLE_PRODUCTS, values, COLUMN_ID + " = ?",
                    new String[]{String.valueOf(product.getId())});
            int difference = product.getQuantity() - previousQuantity;
            if (result > 0 && difference != 0) {
                addMovement(db, product.getId(), difference > 0 ? "IN" : "OUT",
                        Math.abs(difference), "PRODUCT_EDIT", previousQuantity, product.getQuantity(),
                        product.getBarcode());
            }
            db.setTransactionSuccessful();
            return result;
        } finally {
            db.endTransaction();
            db.close();
        }
    }

    private int getQuantity(SQLiteDatabase db, long productId) {
        Cursor cursor = db.query(TABLE_PRODUCTS, new String[]{COLUMN_QUANTITY},
                COLUMN_ID + " = ?", new String[]{String.valueOf(productId)},
                null, null, null);
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }

    private void addMovement(SQLiteDatabase db, long productId, String type, int quantity,
                              String reason, int stockBefore, int stockAfter, String barcode) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_MOVEMENT_PRODUCT_ID, productId);
        values.put(COLUMN_MOVEMENT_TYPE, type);
        values.put(COLUMN_MOVEMENT_QUANTITY, quantity);
        values.put(COLUMN_MOVEMENT_CREATED_AT, System.currentTimeMillis());
        values.put(COLUMN_MOVEMENT_REASON, reason);
        values.put(COLUMN_MOVEMENT_STOCK_BEFORE, stockBefore);
        values.put(COLUMN_MOVEMENT_STOCK_AFTER, stockAfter);
        values.put(COLUMN_MOVEMENT_BARCODE, barcode);
        db.insertOrThrow(TABLE_MOVEMENTS, null, values);
    }

    private void putBarcode(ContentValues values, String barcode) {
        String normalized = ProductBarcodeRules.normalize(barcode);
        if (normalized == null) {
            values.putNull(COLUMN_BARCODE);
        } else {
            values.put(COLUMN_BARCODE, normalized);
        }
    }

    public boolean isBarcodeUsed(String barcode, long exceptProductId) {
        String normalized = ProductBarcodeRules.normalize(barcode);
        if (normalized == null) {
            return false;
        }

        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_PRODUCTS, new String[]{COLUMN_ID},
                COLUMN_BARCODE + " = ? AND " + COLUMN_ID + " != ?",
                new String[]{normalized, String.valueOf(exceptProductId)}, null, null, null);
        try {
            return cursor.moveToFirst();
        } finally {
            cursor.close();
            db.close();
        }
    }

    public Product getProductByBarcode(String barcode) {
        String normalized = ProductBarcodeRules.normalize(barcode);
        if (normalized == null) {
            return null;
        }

        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_PRODUCTS, null, COLUMN_BARCODE + " = ?",
                new String[]{normalized}, null, null, null, "1");
        try {
            return cursor.moveToFirst() ? readProduct(cursor) : null;
        } finally {
            cursor.close();
            db.close();
        }
    }

    public StockAdjustment adjustStockByBarcode(String barcode, boolean entry,
                                                 int amount, String reason) {
        String normalized = ProductBarcodeRules.normalize(barcode);
        if (normalized == null || amount <= 0) {
            return new StockAdjustment(StockAdjustmentStatus.INVALID_QUANTITY, null, 0, 0);
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Cursor cursor = db.query(TABLE_PRODUCTS, null, COLUMN_BARCODE + " = ?",
                    new String[]{normalized}, null, null, null, "1");
            Product product;
            try {
                product = cursor.moveToFirst() ? readProduct(cursor) : null;
            } finally {
                cursor.close();
            }
            if (product == null) {
                return new StockAdjustment(StockAdjustmentStatus.PRODUCT_NOT_FOUND, null, 0, 0);
            }

            int stockBefore = product.getQuantity();
            StockAdjustmentRules.Result change = StockAdjustmentRules.apply(stockBefore, amount, entry);
            if (!change.isValid()) {
                StockAdjustmentStatus status = change.getError() == StockAdjustmentRules.Error.NEGATIVE_STOCK
                        ? StockAdjustmentStatus.INSUFFICIENT_STOCK
                        : StockAdjustmentStatus.INVALID_QUANTITY;
                return new StockAdjustment(status, product, stockBefore, stockBefore);
            }

            int stockAfter = change.getQuantityAfter();
            ContentValues values = new ContentValues();
            values.put(COLUMN_QUANTITY, stockAfter);
            int updated = db.update(TABLE_PRODUCTS, values, COLUMN_ID + " = ?",
                    new String[]{String.valueOf(product.getId())});
            if (updated != 1) {
                throw new SQLiteException("Não foi possível atualizar o estoque do produto");
            }
            addMovement(db, product.getId(), entry ? "IN" : "OUT", amount,
                    reason, stockBefore, stockAfter, product.getBarcode());
            db.setTransactionSuccessful();
            product.setQuantity(stockAfter);
            return new StockAdjustment(StockAdjustmentStatus.UPDATED, product, stockBefore, stockAfter);
        } finally {
            db.endTransaction();
            db.close();
        }
    }

    public void deleteProduct(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_PRODUCTS, COLUMN_ID + " = ?", new String[]{String.valueOf(id)});
        db.close();
    }

    public List<Product> getAllProducts() {
        List<Product> products = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_PRODUCTS + " ORDER BY " + COLUMN_ID + " DESC", null);

        if (cursor.moveToFirst()) {
            do {
                products.add(readProduct(cursor));
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return products;
    }

    public List<Movement> getRecentMovements(int limit) {
        List<Movement> movements = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String query = "SELECT p." + COLUMN_NAME + ", m." + COLUMN_MOVEMENT_TYPE + ", m."
                + COLUMN_MOVEMENT_QUANTITY + ", m." + COLUMN_MOVEMENT_CREATED_AT
                + ", m." + COLUMN_MOVEMENT_REASON + ", m." + COLUMN_MOVEMENT_STOCK_BEFORE
                + ", m." + COLUMN_MOVEMENT_STOCK_AFTER + ", m." + COLUMN_MOVEMENT_BARCODE
                + " FROM " + TABLE_MOVEMENTS + " m INNER JOIN " + TABLE_PRODUCTS + " p ON p."
                + COLUMN_ID + " = m." + COLUMN_MOVEMENT_PRODUCT_ID
                + " ORDER BY m." + COLUMN_MOVEMENT_CREATED_AT + " DESC LIMIT ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(limit)});
        try {
            while (cursor.moveToNext()) {
                movements.add(readMovement(cursor));
            }
        } finally {
            cursor.close();
            db.close();
        }
        return movements;
    }

    public List<String> getMostMovedProducts(int limit) {
        List<String> products = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String query = "SELECT p." + COLUMN_NAME + ", SUM(m." + COLUMN_MOVEMENT_QUANTITY + ") total"
                + " FROM " + TABLE_MOVEMENTS + " m INNER JOIN " + TABLE_PRODUCTS + " p ON p."
                + COLUMN_ID + " = m." + COLUMN_MOVEMENT_PRODUCT_ID
                + " GROUP BY m." + COLUMN_MOVEMENT_PRODUCT_ID
                + " ORDER BY total DESC LIMIT ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(limit)});
        try {
            while (cursor.moveToNext()) {
                products.add(cursor.getString(0) + " (" + cursor.getInt(1) + ")");
            }
        } finally {
            cursor.close();
            db.close();
        }
        return products;
    }

    public List<Movement> getMovementsSince(long sinceMillis, int limit) {
        List<Movement> movements = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String query = "SELECT p." + COLUMN_NAME + ", m." + COLUMN_MOVEMENT_TYPE + ", m."
                + COLUMN_MOVEMENT_QUANTITY + ", m." + COLUMN_MOVEMENT_CREATED_AT
                + ", m." + COLUMN_MOVEMENT_REASON + ", m." + COLUMN_MOVEMENT_STOCK_BEFORE
                + ", m." + COLUMN_MOVEMENT_STOCK_AFTER + ", m." + COLUMN_MOVEMENT_BARCODE
                + " FROM " + TABLE_MOVEMENTS + " m INNER JOIN " + TABLE_PRODUCTS + " p ON p."
                + COLUMN_ID + " = m." + COLUMN_MOVEMENT_PRODUCT_ID
                + " WHERE m." + COLUMN_MOVEMENT_CREATED_AT + " >= ? ORDER BY m."
                + COLUMN_MOVEMENT_CREATED_AT + " DESC LIMIT ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(sinceMillis), String.valueOf(limit)});
        try {
            while (cursor.moveToNext()) {
                movements.add(readMovement(cursor));
            }
        } finally {
            cursor.close();
            db.close();
        }
        return movements;
    }

    private Product readProduct(Cursor cursor) {
        Product product = new Product();
        product.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)));
        product.setName(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME)));
        product.setDescription(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DESCRIPTION)));
        product.setLocation(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_LOCATION)));
        product.setQuantity(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_QUANTITY)));
        product.setCostPrice(cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_COST_PRICE)));
        product.setSalePrice(cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_SALE_PRICE)));
        product.setImagePath(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_IMAGE_PATH)));
        product.setBarcode(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_BARCODE)));
        product.setCategory(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CATEGORY)));
        product.setActive(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_ACTIVE)) == 1);
        product.setMinimumStock(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_MINIMUM_STOCK)));
        return product;
    }

    private Movement readMovement(Cursor cursor) {
        Integer stockBefore = cursor.isNull(5) ? null : cursor.getInt(5);
        Integer stockAfter = cursor.isNull(6) ? null : cursor.getInt(6);
        return new Movement(cursor.getString(0), cursor.getString(1),
                cursor.getInt(2), cursor.getLong(3), cursor.getString(4),
                stockBefore, stockAfter, cursor.getString(7));
    }
}
