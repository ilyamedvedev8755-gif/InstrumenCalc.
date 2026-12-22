package com.example.instrumentcalc

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlin.math.ceil

data class Part(val id: Long, val code: String, val name: String, val material: String = "")
data class Operation(val id: Long, val partId: Long, val name: String)
data class Tool(val id: Long, val name: String, val article: String, val manufacturer: String, val designation: String, val durability: Double, val note: String)
data class ToolUsage(val partId: Long, val partCode: String, val partName: String, val operationId: Long, val operationName: String)
data class OrderPart(val id: Long, val partId: Long, val quantity: Int)
data class NeedRow(val partId: Long, val partCode: String, val partName: String, val operation: String, val tool: String, val article: String, val manufacturer: String, val designation: String, val durability: Double, val baseNeed: Int, val reserveNeed: Int, val rawNeed: Double)
data class SummaryRow(val partId: Long, val partCode: String, val partName: String, val tool: String, val article: String, val manufacturer: String, val quantity: Int)
data class Warehouse(val id:Long,val name:String)
data class WarehouseStock(val warehouseId:Long,val warehouseName:String,val toolId:Long,val quantity:Int)

class AppDb(context: Context) : SQLiteOpenHelper(context, "instrument_calc.db", null, 5) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE parts(id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL, name TEXT NOT NULL, material TEXT DEFAULT '')")
        db.execSQL("CREATE TABLE operations(id INTEGER PRIMARY KEY AUTOINCREMENT, part_id INTEGER NOT NULL, name TEXT NOT NULL)")
        db.execSQL("CREATE TABLE tools(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, durability INTEGER NOT NULL CHECK(durability>0), manufacturer TEXT NOT NULL, article TEXT NOT NULL DEFAULT '', designation TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE operation_tools(operation_id INTEGER NOT NULL, tool_id INTEGER NOT NULL, durability INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(operation_id,tool_id), FOREIGN KEY(operation_id) REFERENCES operations(id) ON DELETE CASCADE, FOREIGN KEY(tool_id) REFERENCES tools(id) ON DELETE CASCADE)")
        db.execSQL("CREATE TABLE orders(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, created_at TEXT DEFAULT CURRENT_TIMESTAMP)")
        db.execSQL("CREATE TABLE order_items(id INTEGER PRIMARY KEY AUTOINCREMENT, order_id INTEGER NOT NULL, part_id INTEGER NOT NULL, quantity INTEGER NOT NULL CHECK(quantity>0))")
        db.execSQL("CREATE INDEX idx_ops_part ON operations(part_id)")
        db.execSQL("CREATE INDEX idx_operation_tools_tool ON operation_tools(tool_id)")
        db.execSQL("CREATE INDEX idx_tools_article ON tools(article COLLATE NOCASE)")
        db.execSQL("CREATE TABLE warehouses(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE COLLATE NOCASE)")
        db.execSQL("CREATE TABLE warehouse_stock(warehouse_id INTEGER NOT NULL, tool_id INTEGER NOT NULL, quantity INTEGER NOT NULL DEFAULT 0 CHECK(quantity>=0), PRIMARY KEY(warehouse_id,tool_id), FOREIGN KEY(warehouse_id) REFERENCES warehouses(id) ON DELETE CASCADE, FOREIGN KEY(tool_id) REFERENCES tools(id) ON DELETE CASCADE)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tools ADD COLUMN article TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE tools ADD COLUMN designation TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE tools ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tools_article ON tools(article COLLATE NOCASE)")
        }
        if (oldVersion < 3) {
            db.beginTransaction()
            try {
                db.execSQL("ALTER TABLE tools RENAME TO tools_legacy")
                db.execSQL("CREATE TABLE tools(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, durability INTEGER NOT NULL CHECK(durability>0), manufacturer TEXT NOT NULL, article TEXT NOT NULL DEFAULT '', designation TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT '')")
                db.execSQL("CREATE TABLE operation_tools(operation_id INTEGER NOT NULL, tool_id INTEGER NOT NULL, PRIMARY KEY(operation_id,tool_id), FOREIGN KEY(operation_id) REFERENCES operations(id) ON DELETE CASCADE, FOREIGN KEY(tool_id) REFERENCES tools(id) ON DELETE CASCADE)")
                db.execSQL("INSERT INTO tools(name,durability,manufacturer,article,designation,note) SELECT name,MAX(durability),manufacturer,article,designation,MAX(note) FROM tools_legacy GROUP BY CASE WHEN TRIM(article)<>'' THEN LOWER(TRIM(article))||'|'||LOWER(TRIM(manufacturer))||'|'||LOWER(TRIM(designation)) ELSE LOWER(TRIM(name))||'|'||LOWER(TRIM(manufacturer))||'|'||LOWER(TRIM(designation)) END")
                db.execSQL("INSERT OR IGNORE INTO operation_tools(operation_id,tool_id) SELECT old.operation_id,new.id FROM tools_legacy old JOIN tools new ON (CASE WHEN TRIM(old.article)<>'' THEN LOWER(TRIM(old.article))||'|'||LOWER(TRIM(old.manufacturer))||'|'||LOWER(TRIM(old.designation)) ELSE LOWER(TRIM(old.name))||'|'||LOWER(TRIM(old.manufacturer))||'|'||LOWER(TRIM(old.designation)) END)=(CASE WHEN TRIM(new.article)<>'' THEN LOWER(TRIM(new.article))||'|'||LOWER(TRIM(new.manufacturer))||'|'||LOWER(TRIM(new.designation)) ELSE LOWER(TRIM(new.name))||'|'||LOWER(TRIM(new.manufacturer))||'|'||LOWER(TRIM(new.designation)) END)")
                db.execSQL("DROP TABLE tools_legacy")
                db.execSQL("CREATE INDEX idx_operation_tools_tool ON operation_tools(tool_id)")
                db.execSQL("CREATE INDEX idx_tools_article ON tools(article COLLATE NOCASE)")
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE operation_tools ADD COLUMN durability INTEGER NOT NULL DEFAULT 1")
            db.execSQL("UPDATE operation_tools SET durability=COALESCE((SELECT durability FROM tools WHERE tools.id=operation_tools.tool_id),1)")
        }
        if (oldVersion < 5) {
            db.execSQL("CREATE TABLE warehouses(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE COLLATE NOCASE)")
            db.execSQL("CREATE TABLE warehouse_stock(warehouse_id INTEGER NOT NULL, tool_id INTEGER NOT NULL, quantity INTEGER NOT NULL DEFAULT 0 CHECK(quantity>=0), PRIMARY KEY(warehouse_id,tool_id), FOREIGN KEY(warehouse_id) REFERENCES warehouses(id) ON DELETE CASCADE, FOREIGN KEY(tool_id) REFERENCES tools(id) ON DELETE CASCADE)")
        }
    }
    private fun toolFromCursor(c: android.database.Cursor) = Tool(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getDouble(5),c.getString(6))
    private val toolColumns = "id,name,article,manufacturer,designation,durability,note"
    fun addPart(code: String, name: String, material: String) {
        writableDatabase.insertOrThrow("parts", null, ContentValues().apply { put("code", code.trim()); put("name", name.trim()); put("material", material.trim()) })
    }
    fun parts(): List<Part> {
        val out=mutableListOf<Part>(); readableDatabase.rawQuery("SELECT id,code,name,material FROM parts ORDER BY code",null).use { while(it.moveToNext()) out+=Part(it.getLong(0),it.getString(1),it.getString(2),it.getString(3)) }; return out
    }
    fun addOperation(partId:Long,name:String) { writableDatabase.insertOrThrow("operations",null,ContentValues().apply{put("part_id",partId);put("name",name.trim())}) }
    fun addOperationAndGetId(partId:Long,name:String):Long = writableDatabase.insertOrThrow("operations",null,ContentValues().apply{put("part_id",partId);put("name",name.trim())})
    fun operations(partId:Long):List<Operation> { val out=mutableListOf<Operation>(); readableDatabase.rawQuery("SELECT id,part_id,name FROM operations WHERE part_id=? ORDER BY id",arrayOf(partId.toString())).use{while(it.moveToNext())out+=Operation(it.getLong(0),it.getLong(1),it.getString(2))};return out }
    fun saveTool(toolId:Long?,name:String,durability:Int,manufacturer:String,article:String,designation:String,note:String):Long {
        val values=ContentValues().apply { put("name",name.trim());put("durability",durability);put("manufacturer",manufacturer.trim());put("article",article.trim());put("designation",designation.trim());put("note",note.trim()) }
        if(toolId!=null) { writableDatabase.update("tools",values,"id=?",arrayOf(toolId.toString())); return toolId }
        val existing=writableDatabase.rawQuery(if(article.isNotBlank()) "SELECT id FROM tools WHERE LOWER(TRIM(article))=LOWER(TRIM(?)) AND LOWER(TRIM(manufacturer))=LOWER(TRIM(?)) AND LOWER(TRIM(designation))=LOWER(TRIM(?)) LIMIT 1" else "SELECT id FROM tools WHERE TRIM(article)='' AND LOWER(TRIM(name))=LOWER(TRIM(?)) AND LOWER(TRIM(manufacturer))=LOWER(TRIM(?)) AND LOWER(TRIM(designation))=LOWER(TRIM(?)) LIMIT 1",if(article.isNotBlank()) arrayOf(article,manufacturer,designation) else arrayOf(name,manufacturer,designation)).use { if(it.moveToFirst()) it.getLong(0) else null }
        if(existing!=null) {
            writableDatabase.update("tools",values,"id=?",arrayOf(existing.toString()))
            return existing
        }
        return writableDatabase.insertOrThrow("tools",null,values)
    }
    fun attachToolToOperation(operationId:Long,toolId:Long,durability:Double?=null) { val life=durability ?: (toolById(toolId)?.durability ?: 1.0); writableDatabase.insertWithOnConflict("operation_tools",null,ContentValues().apply{put("operation_id",operationId);put("tool_id",toolId);put("durability",life)},SQLiteDatabase.CONFLICT_REPLACE) }
    fun setOperationToolDurability(operationId:Long,toolId:Long,durability:Double) { writableDatabase.update("operation_tools",ContentValues().apply{put("durability",durability)},"operation_id=? AND tool_id=?",arrayOf(operationId.toString(),toolId.toString())) }
    fun addTool(operationId:Long,name:String,durability:Int,manufacturer:String,article:String,designation:String,note:String):Long { val id=saveTool(null,name,durability,manufacturer,article,designation,note);attachToolToOperation(operationId,id);return id }
    fun allTools():List<Tool> { val out=mutableListOf<Tool>();readableDatabase.rawQuery("SELECT $toolColumns FROM tools ORDER BY article,manufacturer,name",null).use{while(it.moveToNext())out+=toolFromCursor(it)};return out }
    fun toolsForOperation(operationId:Long):List<Tool> { val out=mutableListOf<Tool>();readableDatabase.rawQuery("SELECT t.id,t.name,t.article,t.manufacturer,t.designation,ot.durability,t.note FROM tools t JOIN operation_tools ot ON ot.tool_id=t.id WHERE ot.operation_id=? ORDER BY t.article,t.name",arrayOf(operationId.toString())).use{while(it.moveToNext())out+=toolFromCursor(it)};return out }
    fun toolById(toolId:Long):Tool? { readableDatabase.rawQuery("SELECT $toolColumns FROM tools WHERE id=?",arrayOf(toolId.toString())).use{if(it.moveToFirst())return toolFromCursor(it)};return null }
    fun searchToolsByArticle(query:String):List<Tool> { val q=query.trim();if(q.isEmpty())return emptyList();val out=mutableListOf<Tool>();readableDatabase.rawQuery("SELECT $toolColumns FROM tools WHERE article LIKE ? COLLATE NOCASE ORDER BY article,manufacturer,name",arrayOf("%$q%")).use{while(it.moveToNext())out+=toolFromCursor(it)};return out }
    fun toolUsages(toolId:Long):List<ToolUsage> { val out=mutableListOf<ToolUsage>();val sql="SELECT p.id,p.code,p.name,o.id,o.name FROM operation_tools ot JOIN operations o ON o.id=ot.operation_id JOIN parts p ON p.id=o.part_id WHERE ot.tool_id=? ORDER BY p.code,o.id";readableDatabase.rawQuery(sql,arrayOf(toolId.toString())).use{while(it.moveToNext())out+=ToolUsage(it.getLong(0),it.getString(1),it.getString(2),it.getLong(3),it.getString(4))};return out }
    fun toolsForPart(partId:Long):List<String> { val out=mutableListOf<String>();readableDatabase.rawQuery("SELECT o.name || ' → ' || t.name || ' (артикул: ' || t.article || ', производитель: ' || t.manufacturer || ', стойкость: ' || ot.durability || ')' FROM operations o JOIN operation_tools ot ON ot.operation_id=o.id JOIN tools t ON t.id=ot.tool_id WHERE o.part_id=? ORDER BY o.id,t.id",arrayOf(partId.toString())).use{while(it.moveToNext())out+=it.getString(0)};return out }
    fun warehouses():List<Warehouse> {
        val out=mutableListOf<Warehouse>()
        readableDatabase.rawQuery("SELECT id,name FROM warehouses ORDER BY name COLLATE NOCASE",null).use { while(it.moveToNext()) out+=Warehouse(it.getLong(0),it.getString(1)) }
        return out
    }
    fun createWarehouse(name:String):Long = writableDatabase.insertOrThrow("warehouses",null,ContentValues().apply{put("name",name.trim())})
    fun deleteWarehouse(id:Long) {
        writableDatabase.delete("warehouse_stock","warehouse_id=?",arrayOf(id.toString()))
        writableDatabase.delete("warehouses","id=?",arrayOf(id.toString()))
    }
    fun warehouseStock(warehouseId:Long):List<WarehouseStock> {
        val out=mutableListOf<WarehouseStock>()
        val sql="SELECT ws.warehouse_id,w.name,ws.tool_id,ws.quantity FROM warehouse_stock ws JOIN warehouses w ON w.id=ws.warehouse_id WHERE ws.warehouse_id=? ORDER BY ws.quantity DESC,ws.tool_id"
        readableDatabase.rawQuery(sql,arrayOf(warehouseId.toString())).use { while(it.moveToNext()) out+=WarehouseStock(it.getLong(0),it.getString(1),it.getLong(2),it.getInt(3)) }
        return out
    }
    fun stockForTool(toolId:Long):List<WarehouseStock> {
        val out=mutableListOf<WarehouseStock>()
        val sql="SELECT ws.warehouse_id,w.name,ws.tool_id,ws.quantity FROM warehouse_stock ws JOIN warehouses w ON w.id=ws.warehouse_id WHERE ws.tool_id=? ORDER BY w.name COLLATE NOCASE"
        readableDatabase.rawQuery(sql,arrayOf(toolId.toString())).use { while(it.moveToNext()) out+=WarehouseStock(it.getLong(0),it.getString(1),it.getLong(2),it.getInt(3)) }
        return out
    }
    fun changeStock(warehouseId:Long,toolId:Long,delta:Int) {
        require(delta!=0)
        writableDatabase.beginTransaction()
        try {
            val current=writableDatabase.rawQuery("SELECT quantity FROM warehouse_stock WHERE warehouse_id=? AND tool_id=?",arrayOf(warehouseId.toString(),toolId.toString())).use { if(it.moveToFirst()) it.getInt(0) else 0 }
            val next=current+delta
            require(next>=0) { "На складе недостаточно инструмента для списания" }
            writableDatabase.insertWithOnConflict("warehouse_stock",null,ContentValues().apply{put("warehouse_id",warehouseId);put("tool_id",toolId);put("quantity",next)},SQLiteDatabase.CONFLICT_REPLACE)
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }
    fun totalStock(toolId:Long):Int {
        readableDatabase.rawQuery("SELECT COALESCE(SUM(quantity),0) FROM warehouse_stock WHERE tool_id=?",arrayOf(toolId.toString())).use { return if(it.moveToFirst()) it.getInt(0) else 0 }
    }
    fun createOrder(name:String):Long=writableDatabase.insertOrThrow("orders",null,ContentValues().apply{put("name",name.trim())})
    fun addOrderPart(orderId:Long,partId:Long,quantity:Int){writableDatabase.insertOrThrow("order_items",null,ContentValues().apply{put("order_id",orderId);put("part_id",partId);put("quantity",quantity)})}
    fun orderItems(orderId:Long):List<OrderPart>{val out=mutableListOf<OrderPart>();readableDatabase.rawQuery("SELECT id,part_id,quantity FROM order_items WHERE order_id=? ORDER BY id",arrayOf(orderId.toString())).use{while(it.moveToNext())out+=OrderPart(it.getLong(0),it.getLong(1),it.getInt(2))};return out}
    fun calculate(orderId:Long,reservePercent:Int):List<NeedRow>{val out=mutableListOf<NeedRow>();val sql="SELECT p.id,p.code,p.name,o.name,t.name,t.article,t.manufacturer,t.designation,ot.durability,oi.quantity FROM order_items oi JOIN parts p ON p.id=oi.part_id JOIN operations o ON o.part_id=p.id JOIN operation_tools ot ON ot.operation_id=o.id JOIN tools t ON t.id=ot.tool_id WHERE oi.order_id=? ORDER BY p.code,o.id,t.id";readableDatabase.rawQuery(sql,arrayOf(orderId.toString())).use{while(it.moveToNext()){val d=it.getDouble(8);val q=it.getInt(9);val raw=if(d>0)q.toDouble()/d else 0.0;out+=NeedRow(it.getLong(0),it.getString(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),it.getString(6),it.getString(7),d,ceil(raw).toInt(),ceil(raw*(1.0+reservePercent/100.0)).toInt(),raw)}};return out}
    fun summary(rows:List<NeedRow>,reservePercent:Int=10):List<SummaryRow>{return rows.groupBy{val identity=if(it.article.isNotBlank())it.article.trim().lowercase()else it.tool.trim().lowercase();listOf(it.partId.toString(),identity,it.manufacturer.trim().lowercase(),it.designation.trim().lowercase())}.map{(_,v)->val f=v.first();SummaryRow(f.partId,f.partCode,f.partName,f.tool,f.article,f.manufacturer,ceil(v.sumOf{it.rawNeed}*(1.0+reservePercent/100.0)).toInt())}.sortedWith(compareBy<SummaryRow>{it.partCode}.thenBy{it.article}.thenBy{it.tool})}
    fun updatePart(id:Long,code:String,name:String,material:String) {
        writableDatabase.update("parts",ContentValues().apply{put("code",code.trim());put("name",name.trim());put("material",material.trim())},"id=?",arrayOf(id.toString()))
    }
    fun deletePart(id:Long) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.execSQL("DELETE FROM operation_tools WHERE operation_id IN (SELECT id FROM operations WHERE part_id=?)",arrayOf(id))
            writableDatabase.delete("operations","part_id=?",arrayOf(id.toString()))
            writableDatabase.delete("order_items","part_id=?",arrayOf(id.toString()))
            writableDatabase.delete("parts","id=?",arrayOf(id.toString()))
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }
    fun updateOperation(id:Long,name:String) {
        writableDatabase.update("operations",ContentValues().apply{put("name",name.trim())},"id=?",arrayOf(id.toString()))
    }
    fun deleteOperation(id:Long) { writableDatabase.delete("operations","id=?",arrayOf(id.toString())) }
    fun detachToolFromOperation(operationId:Long,toolId:Long) {
        writableDatabase.delete("operation_tools","operation_id=? AND tool_id=?",arrayOf(operationId.toString(),toolId.toString()))
    }
    fun deleteTool(toolId:Long) { writableDatabase.delete("tools","id=?",arrayOf(toolId.toString())) }
    fun orders():List<Pair<Long,String>> {
        val out=mutableListOf<Pair<Long,String>>()
        readableDatabase.rawQuery("SELECT id,name FROM orders ORDER BY id DESC",null).use{while(it.moveToNext())out+=it.getLong(0) to it.getString(1)}
        return out
    }
    fun updateOrderPart(itemId:Long,quantity:Int) { writableDatabase.update("order_items",ContentValues().apply{put("quantity",quantity)},"id=?",arrayOf(itemId.toString())) }
    fun deleteOrderPart(itemId:Long) { writableDatabase.delete("order_items","id=?",arrayOf(itemId.toString())) }
    fun deleteOrder(orderId:Long) {
        writableDatabase.delete("order_items","order_id=?",arrayOf(orderId.toString()))
        writableDatabase.delete("orders","id=?",arrayOf(orderId.toString()))
    }
    fun clearAllData() {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("operation_tools",null,null)
            writableDatabase.delete("order_items",null,null)
            writableDatabase.delete("operations",null,null)
            writableDatabase.delete("orders",null,null)
            writableDatabase.delete("parts",null,null)
            writableDatabase.delete("tools",null,null)
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }

}
