package com.example.instrumentcalc

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlin.math.ceil

data class Part(val id: Long, val code: String, val name: String)
data class Operation(val id: Long, val partId: Long, val name: String)
data class Tool(val id: Long, val operationId: Long, val name: String, val article: String, val manufacturer: String, val designation: String, val durability: Int, val note: String)
data class ToolUsage(val partId: Long, val partCode: String, val partName: String, val operationId: Long, val operationName: String)
data class OrderPart(val id: Long, val partId: Long, val quantity: Int)
data class NeedRow(val partCode: String, val partName: String, val operation: String, val tool: String, val durability: Int, val baseNeed: Int, val reserveNeed: Int)
data class SummaryRow(val partCode: String, val partName: String, val tool: String, val quantity: Int)

class AppDb(context: Context) : SQLiteOpenHelper(context, "instrument_calc.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE parts(id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL, name TEXT NOT NULL, material TEXT DEFAULT '')")
        db.execSQL("CREATE TABLE operations(id INTEGER PRIMARY KEY AUTOINCREMENT, part_id INTEGER NOT NULL, name TEXT NOT NULL)")
        db.execSQL("CREATE TABLE tools(id INTEGER PRIMARY KEY AUTOINCREMENT, operation_id INTEGER NOT NULL, name TEXT NOT NULL, durability INTEGER NOT NULL CHECK(durability>0), manufacturer TEXT NOT NULL DEFAULT '', article TEXT NOT NULL DEFAULT '', designation TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE orders(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, created_at TEXT DEFAULT CURRENT_TIMESTAMP)")
        db.execSQL("CREATE TABLE order_items(id INTEGER PRIMARY KEY AUTOINCREMENT, order_id INTEGER NOT NULL, part_id INTEGER NOT NULL, quantity INTEGER NOT NULL CHECK(quantity>0))")
        db.execSQL("CREATE INDEX idx_ops_part ON operations(part_id)")
        db.execSQL("CREATE INDEX idx_tools_op ON tools(operation_id)")
        db.execSQL("CREATE INDEX idx_tools_article ON tools(article COLLATE NOCASE)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tools ADD COLUMN article TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE tools ADD COLUMN designation TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE tools ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tools_article ON tools(article COLLATE NOCASE)")
        }
    }
    fun addPart(code: String, name: String, material: String) {
        writableDatabase.insertOrThrow("parts", null, ContentValues().apply { put("code", code.trim()); put("name", name.trim()); put("material", material.trim()) })
    }
    fun parts(): List<Part> {
        val out=mutableListOf<Part>(); readableDatabase.rawQuery("SELECT id,code,name FROM parts ORDER BY code",null).use { while(it.moveToNext()) out+=Part(it.getLong(0),it.getString(1),it.getString(2)) }; return out
    }
    fun addOperation(partId:Long,name:String) { writableDatabase.insertOrThrow("operations",null,ContentValues().apply{put("part_id",partId);put("name",name.trim())}) }
    fun operations(partId:Long):List<Operation> { val out=mutableListOf<Operation>(); readableDatabase.rawQuery("SELECT id,part_id,name FROM operations WHERE part_id=? ORDER BY id",arrayOf(partId.toString())).use{while(it.moveToNext())out+=Operation(it.getLong(0),it.getLong(1),it.getString(2))};return out }
    fun addTool(operationId:Long,name:String,durability:Int,manufacturer:String,article:String,designation:String,note:String) {
        writableDatabase.insertOrThrow("tools",null,ContentValues().apply { put("operation_id",operationId);put("name",name.trim());put("durability",durability);put("manufacturer",manufacturer.trim());put("article",article.trim());put("designation",designation.trim());put("note",note.trim()) })
    }
    fun toolsForOperation(operationId:Long):List<Tool> {
        val out=mutableListOf<Tool>(); readableDatabase.rawQuery("SELECT id,operation_id,name,article,manufacturer,designation,durability,note FROM tools WHERE operation_id=? ORDER BY id",arrayOf(operationId.toString())).use{while(it.moveToNext())out+=Tool(it.getLong(0),it.getLong(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),it.getInt(6),it.getString(7))};return out
    }
    fun toolById(toolId:Long):Tool? { readableDatabase.rawQuery("SELECT id,operation_id,name,article,manufacturer,designation,durability,note FROM tools WHERE id=?",arrayOf(toolId.toString())).use{if(it.moveToFirst())return Tool(it.getLong(0),it.getLong(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),it.getInt(6),it.getString(7))};return null }
    fun searchToolsByArticle(query:String):List<Tool> {
        val q=query.trim(); if(q.isEmpty())return emptyList(); val out=mutableListOf<Tool>()
        readableDatabase.rawQuery("SELECT id,operation_id,name,article,manufacturer,designation,durability,note FROM tools WHERE article LIKE ? COLLATE NOCASE ORDER BY article,manufacturer,name",arrayOf("%$q%")).use{while(it.moveToNext())out+=Tool(it.getLong(0),it.getLong(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),it.getInt(6),it.getString(7))};return out
    }
    fun toolUsages(toolId:Long):List<ToolUsage> {
        val out=mutableListOf<ToolUsage>(); val sql="SELECT p.id,p.code,p.name,o.id,o.name FROM tools t JOIN operations o ON o.id=t.operation_id JOIN parts p ON p.id=o.part_id WHERE t.id=? ORDER BY p.code,o.id"
        readableDatabase.rawQuery(sql,arrayOf(toolId.toString())).use{while(it.moveToNext())out+=ToolUsage(it.getLong(0),it.getString(1),it.getString(2),it.getLong(3),it.getString(4))};return out
    }
    fun toolsForPart(partId:Long):List<String> { val out=mutableListOf<String>(); readableDatabase.rawQuery("SELECT o.name || ' → ' || t.name || ' (артикул: ' || t.article || ', производитель: ' || t.manufacturer || ', стойкость: ' || t.durability || ')' FROM operations o JOIN tools t ON t.operation_id=o.id WHERE o.part_id=? ORDER BY o.id,t.id",arrayOf(partId.toString())).use{while(it.moveToNext())out+=it.getString(0)};return out }
    fun createOrder(name:String):Long=writableDatabase.insertOrThrow("orders",null,ContentValues().apply{put("name",name.trim())})
    fun addOrderPart(orderId:Long,partId:Long,quantity:Int){writableDatabase.insertOrThrow("order_items",null,ContentValues().apply{put("order_id",orderId);put("part_id",partId);put("quantity",quantity)})}
    fun orderItems(orderId:Long):List<OrderPart>{val out=mutableListOf<OrderPart>();readableDatabase.rawQuery("SELECT id,part_id,quantity FROM order_items WHERE order_id=? ORDER BY id",arrayOf(orderId.toString())).use{while(it.moveToNext())out+=OrderPart(it.getLong(0),it.getLong(1),it.getInt(2))};return out}
    fun calculate(orderId:Long,reservePercent:Int):List<NeedRow>{val out=mutableListOf<NeedRow>();val sql="SELECT p.code,p.name,o.name,t.name,t.durability,oi.quantity FROM order_items oi JOIN parts p ON p.id=oi.part_id JOIN operations o ON o.part_id=p.id JOIN tools t ON t.operation_id=o.id WHERE oi.order_id=? ORDER BY p.code,o.id,t.id";readableDatabase.rawQuery(sql,arrayOf(orderId.toString())).use{while(it.moveToNext()){val d=it.getInt(4);val q=it.getInt(5);val base=if(d>0)ceil(q.toDouble()/d).toInt() else 0;val total=if(d>0)ceil(q.toDouble()/d*(1.0+reservePercent/100.0)).toInt() else 0;out+=NeedRow(it.getString(0),it.getString(1),it.getString(2),it.getString(3),d,base,total)}};return out}
    fun summary(rows:List<NeedRow>):List<SummaryRow> = rows.groupBy{Triple(it.partCode,it.partName,it.tool)}.map{(k,v)->SummaryRow(k.first,k.second,k.third,v.sumOf{it.reserveNeed})}.sortedWith(compareBy<SummaryRow>{it.partCode}.thenBy{it.tool})
}
