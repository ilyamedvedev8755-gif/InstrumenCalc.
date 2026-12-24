package com.example.instrumentcalc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.ceil

class MainActivity : Activity() {
    private lateinit var db: AppDb
    private lateinit var root: LinearLayout
    private var selectedPartId = -1L
    private var selectedOpId = -1L
    private var activeOrderId = -1L
    private var reserve = 10
    private val createExcelCode = 301
    private val importExcelCode = 302
    private val backupCode = 303
    private val restoreCode = 304
    private val importToolsCode = 305
    private val importPartsCode = 306
    private val importOperationsCode = 307
    private var importOperationsPartId = -1L
    private var toolLibraryBack: (() -> Unit)? = null
    private var toolFormBack: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = AppDb(this)
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 18, 22, 18); setBackgroundColor(0xFFF4F6F8.toInt()) }
        setContentView(root)
        home()
    }
    private fun title(s: String) { root.addView(TextView(this).apply { text=s; textSize=21f; setTextColor(0xFF123B68.toInt()); setPadding(4,18,4,10); setTypeface(null,1) }) }
    private fun input(h: String, number: Boolean=false): EditText = EditText(this).apply {
        hint=h; textSize=16f; setSingleLine(true); setPadding(dp(12),dp(10),dp(12),dp(10))
        setTextColor(Color.BLACK); setHintTextColor(0xFF666666.toInt())
        if(number) inputType=android.text.InputType.TYPE_CLASS_NUMBER
        background=fieldBackground(); root.addView(this)
    }
    private fun <T> searchPicker(hint:String,items:List<T>,label:(T)->String,onSelect:(T)->Unit) {
        val field=input(hint)
        val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        root.addView(results)
        field.addTextChangedListener(object:android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {
                results.removeAllViews()
                val q=s?.toString()?.trim().orEmpty()
                if(q.isBlank()) return
                items.filter { label(it).contains(q,true) }.take(20).forEach { item ->
                    results.addView(Button(this@MainActivity).apply {
                        text=label(item); isAllCaps=false; setTextColor(0xFF073B78.toInt())
                        background=GradientDrawable().apply { setColor(Color.WHITE); cornerRadius=dp(10).toFloat(); setStroke(dp(1),0xFFC5DAFA.toInt()) }
                        setOnClickListener {
                            val imm=getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                            imm.hideSoftInputFromWindow(field.windowToken,0)
                            field.clearFocus()
                            onSelect(item)
                            field.setText("")
                            results.removeAllViews()
                        }
                    })
                }
            }
            override fun afterTextChanged(s:android.text.Editable?) {}
        })
    }
    private fun issueHero(subtitle:String) {
        val hero=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(16),dp(15),dp(12),dp(15))
            background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(0xFF062C63.toInt(),0xFF1675CE.toInt())).apply { cornerRadius=dp(20).toFloat() }
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,0,0,dp(12)) }; elevation=dp(3).toFloat()
        }
        val words=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; layoutParams=LinearLayout.LayoutParams(0,-2,1f) }
        words.addView(TextView(this).apply { text="РАСЧЁТ ВЫДАЧИ\nИНСТРУМЕНТА"; textSize=18f; typeface=Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE) })
        words.addView(TextView(this).apply { text=subtitle; textSize=13f; setTextColor(0xFFDCEBFF.toInt()); setPadding(0,dp(5),0,0) })
        hero.addView(words)
        hero.addView(TextView(this).apply { text="🔧\n⚙"; textSize=27f; gravity=android.view.Gravity.CENTER; setTextColor(Color.WHITE); layoutParams=LinearLayout.LayoutParams(dp(58),dp(58)) })
        root.addView(hero)
    }
    private fun fieldBackground() = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius=dp(8).toFloat(); setStroke(dp(2),Color.BLACK) }
    private fun formatLife(value:Double):String = if(value % 1.0 == 0.0) value.toLong().toString() else value.toString().replace(".",",")
    private fun parseLife(value:String):Double? = value.trim().replace(",",".").toDoubleOrNull()?.takeIf { it > 0.0 }
    private fun buttonColor(label:String):Int = when {
        label.contains("экспорт",true) || label.contains("выгруз",true) -> 0xFF238443.toInt()
        label.contains("импорт",true) -> 0xFFEF8B22.toInt()
        else -> 0xFF1565C0.toInt()
    }
    private fun btn(s: String, f: () -> Unit) {
        root.addView(Button(this).apply {
            text=s; textSize=15f; isAllCaps=false; setTextColor(Color.WHITE)
            val color=buttonColor(s)
            val endColor=if(color==0xFF238443.toInt()) 0xFF2E9D55.toInt() else if(color==0xFFEF8B22.toInt()) 0xFFFFA33A.toInt() else 0xFF1976D2.toInt()
            background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(color,endColor)).apply{cornerRadius=22f}
            setPadding(18,14,18,14)
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,6,0,6)}
            elevation=3f
            setOnClickListener { f() }
        })
    }
    private fun text(s: String) { root.addView(TextView(this).apply { text=s; textSize=15f; setTextColor(0xFF263746.toInt()); setPadding(8,7,8,7) }) }
    private fun toast(s: String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun dp(value:Int):Int = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun scrollPage() {
        window.statusBarColor = 0xFF063575.toInt()
        window.navigationBarColor = 0xFF073B78.toInt()
        val outer = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(0xFFEAF2FF.toInt()) }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(14),dp(12),dp(14),dp(18)); setBackgroundColor(0xFFEAF2FF.toInt()) }
        scroll.addView(content); outer.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        val nav = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER; setPadding(dp(4),dp(6),dp(4),dp(6)); setBackgroundColor(0xFF073B78.toInt()); elevation=8f }
        fun navItem(icon:String,label:String,action:()->Unit) {
            nav.addView(LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; gravity=android.view.Gravity.CENTER
                layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(3,0,3,0)}
                setPadding(4,8,4,8)
                addView(TextView(this@MainActivity).apply{text=icon;textSize=21f;gravity=android.view.Gravity.CENTER;setTextColor(Color.WHITE)})
                addView(TextView(this@MainActivity).apply{text=label;textSize=11f;gravity=android.view.Gravity.CENTER;setTextColor(0xFFEAF3FF.toInt())})
                setOnClickListener{action()}
            })
        }
        navItem("⌂","Главная") { home() }; navItem("▥","Отчёты") { if(activeOrderId>0) reportPage() else orderPage() }
        navItem("▤","База") { toolLibraryPage() }; navItem("ⓘ","О программе") { aboutPage() }
        outer.addView(nav, LinearLayout.LayoutParams(-1,-2)); setContentView(outer); root=content
        val banner=ImageView(this).apply {
            scaleType=ImageView.ScaleType.CENTER_CROP
            background=GradientDrawable().apply { setColor(0xFF123D66.toInt()); cornerRadius=dp(16).toFloat() }
            clipToOutline=true
            layoutParams=LinearLayout.LayoutParams(-1,dp(150)).apply { setMargins(0,0,0,dp(12)) }
            contentDescription="Ассортимент металлорежущего инструмента"
        }
        content.addView(banner)
        Thread {
            try {
                val url=java.net.URL("https://static.tildacdn.com/tild6636-3031-4533-a534-383333666363/Company.png")
                val connection=url.openConnection().apply { connectTimeout=7000; readTimeout=7000 }
                val bitmap=connection.getInputStream().use { BitmapFactory.decodeStream(it) }
                if(bitmap!=null) runOnUiThread { banner.setImageBitmap(bitmap) }
            } catch (_:Exception) { }
        }.start()
    }
    private fun dashboardRow(a:String,ad:String,af:()->Unit,b:String,bd:String,bf:()->Unit) {
        fun add(label:String,detail:String,icon:String,action:()->Unit) {
            val card=LinearLayout(this).apply {
                orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(14),dp(12),dp(12),dp(12)); minimumHeight=dp(76)
                background=GradientDrawable().apply{setColor(0xFFFDFEFF.toInt());cornerRadius=dp(18).toFloat();setStroke(dp(1),0xFFC5DAFA.toInt())}
                elevation=dp(2).toFloat(); layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(4),0,dp(4))}
                setOnClickListener{action()}
            }
            card.addView(TextView(this).apply{text=icon;textSize=27f;gravity=android.view.Gravity.CENTER;setTextColor(0xFF1264C5.toInt());layoutParams=LinearLayout.LayoutParams(dp(42),-2)})
            val words=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;layoutParams=LinearLayout.LayoutParams(0,-2,1f);setPadding(dp(8),0,dp(4),0)}
            words.addView(TextView(this).apply{text=label;textSize=16f;maxLines=2;typeface=Typeface.DEFAULT_BOLD;setTextColor(0xFF071D43.toInt())})
            words.addView(TextView(this).apply{text=detail;textSize=12f;maxLines=3;setTextColor(0xFF24446F.toInt());setPadding(0,dp(3),0,0)})
            card.addView(words); card.addView(TextView(this).apply{text="›";textSize=26f;setTextColor(0xFF0D55AC.toInt())})
            root.addView(card)
        }
        add(a,ad,"▣",af); add(b,bd,"⚙",bf)
    }
    private fun home() {
        scrollPage()
        val hero=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL; setPadding(dp(16),dp(16),dp(12),dp(16))
            background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(0xFF062C63.toInt(),0xFF1675CE.toInt())).apply{cornerRadius=22f}
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,0,0,dp(10))}; elevation=dp(3).toFloat()
        }
        hero.addView(LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; layoutParams=LinearLayout.LayoutParams(0,-2,1f)
            addView(TextView(this@MainActivity).apply{text="УЧЁТ И ВЫДАЧА\nИНСТРУМЕНТА";textSize=18f;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.WHITE)})
            addView(TextView(this@MainActivity).apply{text="для вашего производства";textSize=14f;setTextColor(0xFFDCEBFF.toInt());setPadding(0,7,0,0)})
        })
        hero.addView(TextView(this).apply{text="⚙\n🔩";textSize=32f;gravity=android.view.Gravity.CENTER;setTextColor(Color.WHITE);layoutParams=LinearLayout.LayoutParams(dp(64),dp(64))})
        root.addView(hero)
        dashboardRow("Детали","Управление деталями",{partsPage()},"Операции","Деталь → операция → инструмент",{operationsPage()})
        dashboardRow("Инструменты","Общая база и поиск",{toolsPage()},"Заказы","Планы и расчёты",{orderPage()})
        dashboardRow("Склад","Склады и остатки инструмента",{warehousePage()},"Расчёт выдачи","Потребность и наличие",{issueCalculationPage()})
        title("Статистика базы")
        val partCount=db.parts().size; val toolCount=db.allTools().size
        val operationCount=db.parts().sumOf { db.operations(it.id).size }
        val stat=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; background=GradientDrawable().apply{setColor(0xFFFCFDFF.toInt());cornerRadius=22f;setStroke(1,0xFFC6DAF6.toInt())}
            setPadding(8,16,8,16); elevation=2f
        }
        fun statCell(icon:String,value:String,label:String) {
            stat.addView(LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; gravity=android.view.Gravity.CENTER; layoutParams=LinearLayout.LayoutParams(0,-2,1f)
                addView(TextView(this@MainActivity).apply{text=icon;textSize=24f;gravity=android.view.Gravity.CENTER;setTextColor(0xFF1264C5.toInt())})
                addView(TextView(this@MainActivity).apply{text=value;textSize=24f;typeface=Typeface.DEFAULT_BOLD;setTextColor(0xFF071D43.toInt())})
                addView(TextView(this@MainActivity).apply{text=label;textSize=12f;gravity=android.view.Gravity.CENTER;setTextColor(0xFF24446F.toInt())})
            })
        }
        statCell("▣",partCount.toString(),"Деталей"); statCell("⚙",operationCount.toString(),"Операций"); statCell("🔧",toolCount.toString(),"Инструментов")
        root.addView(stat)
        root.addView(TextView(this).apply {
            text="🛡  Резерв инструмента: 10%\n      Рекомендуемый запас на план"; textSize=15f; typeface=Typeface.DEFAULT_BOLD
            gravity=android.view.Gravity.CENTER_VERTICAL; setTextColor(0xFF073B78.toInt()); setPadding(16,15,16,15)
            background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(0xFFDCEBFF.toInt(),0xFFB9D7FF.toInt())).apply{cornerRadius=22f;setStroke(2,0xFF8CBFFF.toInt())}
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,14,0,12)}
        })
        title("Дополнительные действия")
        btn("Экспорт всей базы в Excel") { exportDatabase() }; btn("Импорт списка инструментов из Excel") { importToolCatalog() }; btn("Импорт всей базы из Excel") { importDatabase() }
        btn("Резервная копия базы") { backupDatabase() }; btn("Восстановить базу") { restoreDatabase() }
    }
    private fun aboutPage() {
        scrollPage(); title("О программе")
        val toolsImage=ImageView(this).apply {
            scaleType=ImageView.ScaleType.CENTER_CROP
            background=GradientDrawable().apply { setColor(0xFF123D66.toInt()); cornerRadius=dp(16).toFloat() }
            clipToOutline=true
            layoutParams=LinearLayout.LayoutParams(-1,dp(190)).apply { setMargins(0,dp(4),0,dp(10)) }
            contentDescription="Металлорежущие инструменты"
        }
        root.addView(toolsImage)
        Thread {
            try {
                val url=java.net.URL("https://static.tildacdn.com/tild6636-3031-4533-a534-383333666363/Company.png")
                val connection=url.openConnection().apply { connectTimeout=7000; readTimeout=7000 }
                val bitmap=connection.getInputStream().use { android.graphics.BitmapFactory.decodeStream(it) }
                if(bitmap!=null) runOnUiThread { toolsImage.setImageBitmap(bitmap) }
            } catch (_:Exception) { }
        }.start()
        val developer=TextView(this).apply {
            text="Разработчик - Медведев Илья Дмитриевич"
            textSize=17f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFF123B68.toInt())
            gravity=android.view.Gravity.CENTER; setPadding(dp(8),dp(8),dp(8),dp(16))
        }
        root.addView(developer)
        text("Выдача инструмента — приложение для учёта инструмента и выдачи его под производственные задания.")
        text("Стойкость задаётся в количестве деталей отдельно для каждой связки «деталь → операция → инструмент».")
        text("При расчёте применяется резерв по умолчанию 10%. Одинаковые инструменты суммируются только в пределах одной детали.")
        text("Данные хранятся локально на устройстве. Для переноса используйте экспорт Excel или резервную копию базы.")
        btn("Главное меню") { home() }
    }
    // Первый уровень раздела «Детали»: навигационные карточки в стиле главного меню.
    private fun partsPage() {
        scrollPage(); title("ДЕТАЛИ")
        text("Выберите нужный раздел")
        dashboardRow("База деталей","Просмотр и открытие созданных деталей",{partsListPage()},
            "Создать деталь","Добавить новую деталь в базу",{createPartPage()})
        dashboardRow("Назад","Вернуться на главный экран",{home()},
            "Импорт деталей из Excel","Загрузить список деталей из файла",{importParts()})
    }
    // Второй уровень: только список уже созданных деталей.
    private fun partsListPage() {
        scrollPage(); title("БАЗА ДЕТАЛЕЙ")
        val parts=db.parts()
        if(parts.isEmpty()) text("База пока пуста. Создайте первую деталь.")
        else parts.forEach { p -> btn("${p.code} — ${p.name}") { partPage(p.id) } }
        btn("Назад") { partsPage() }
    }
    // Отдельная форма создания детали.
    private fun createPartPage() {
        scrollPage(); title("СОЗДАТЬ ДЕТАЛЬ")
        val code=input("Обозначение детали")
        val name=input("Наименование детали")
        val material=input("Материал")
        btn("Сохранить деталь") {
            if(code.text.isBlank() || name.text.isBlank()) toast("Укажите обозначение и наименование")
            else {
                db.addPart(code.text.toString().trim(),name.text.toString().trim(),material.text.toString().trim())
                toast("Деталь сохранена")
                partsListPage()
            }
        }
        btn("Назад") { partsPage() }
    }
    private fun editPartPage(partId:Long) {
        val p=db.parts().firstOrNull{it.id==partId} ?: return partsPage()
        scrollPage(); title("Редактирование детали")
        val code=input("Обозначение",false).apply{setText(p.code)}
        val name=input("Наименование").apply{setText(p.name)}
        val material=input("Материал").apply{setText(p.material)}
        btn("Сохранить изменения") {
            if(code.text.isBlank() || name.text.isBlank()) toast("Заполните обозначение и наименование")
            else { db.updatePart(partId,code.text.toString(),name.text.toString(),material.text.toString()); partPage(partId) }
        }
        btn("Отмена") { partPage(partId) }
    }
    private fun editOperationPage(operationId:Long,partId:Long) {
        val op=db.operations(partId).firstOrNull{it.id==operationId} ?: return partPage(partId)
        scrollPage(); title("Редактирование операции")
        val name=input("Название операции").apply{setText(op.name)}
        btn("Сохранить") { if(name.text.isBlank()) toast("Введите название") else { db.updateOperation(operationId,name.text.toString()); operationPage(operationId,partId) } }
        btn("Отмена") { operationPage(operationId,partId) }
    }
    private fun partPage(partId: Long) {
        selectedPartId=partId
        val p=db.parts().firstOrNull { it.id==partId } ?: return partsPage()
        scrollPage()
        title("ДЕТАЛЬ")
        text("${p.code} — ${p.name}")
        if(p.material.isNotBlank()) text("Материал: ${p.material}")
        btn("＋ Добавить операцию к этой детали") { addOperationDialog(partId) }
        btn("Импорт операций из Excel для этой детали") { importOperations(partId) }
        btn("Открыть технологическую структуру детали") { structurePage(partId) }
        btn("Изменить деталь") { editPartPage(p.id) }
        btn("Удалить деталь") { AlertDialog.Builder(this).setTitle("Удалить деталь?").setMessage("Будут удалены её операции и привязки инструментов.").setNegativeButton("Отмена",null).setPositiveButton("Удалить") { _,_ -> db.deletePart(partId); partsPage() }.show() }
        title("ОПЕРАЦИИ ЭТОЙ ДЕТАЛИ")
        val ops=db.operations(partId)
        if(ops.isEmpty()) text("Операций пока нет. Нажмите «Добавить операцию к этой детали».")
        ops.forEach { op ->
            btn("⚙  ${op.name}  ·  Назначить инструменты") { operationPage(op.id,partId) }
            val assigned=db.toolsForOperation(op.id)
            if(assigned.isEmpty()) text("Инструменты ещё не назначены")
            else {
                text("ИНСТРУМЕНТЫ ОПЕРАЦИИ: ${assigned.size}")
                assigned.forEachIndexed { index, tool ->
                    val details=listOf(tool.article,tool.name,tool.manufacturer.takeIf{it.isNotBlank()}?.let{"производитель: $it"},tool.designation.takeIf{it.isNotBlank()}?.let{"бух. артикул: $it"}).filterNotNull().joinToString(" · ")
                    root.addView(TextView(this).apply {
                        text="${index+1}. $details\nСтойкость: ${formatLife(tool.durability)} детали"
                        textSize=14f; setTextColor(0xFF102E52.toInt()); setPadding(dp(12),dp(10),dp(12),dp(10))
                        background=GradientDrawable().apply{setColor(Color.WHITE);cornerRadius=dp(12).toFloat();setStroke(dp(1),0xFFD0DFF2.toInt())}
                        layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(3),0,dp(3))}
                    })
                }
            }
        }
        btn("Экспортировать список инструментов в Excel") { exportPartTools(partId) }
        btn("Назад к деталям") { partsPage() }
    }
    private fun addOperationDialog(partId:Long) {
        val field=EditText(this).apply { hint="Например: 010 — Токарная"; setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(0xFF666666.toInt()); background=fieldBackground() }
        AlertDialog.Builder(this).setTitle("Новая операция для детали").setMessage("Операция будет создана внутри выбранной детали.")
            .setView(field).setNegativeButton("Отмена",null).setPositiveButton("Создать") { _,_ ->
                val name=field.text.toString().trim()
                if(name.isBlank()) toast("Введите название операции")
                else { db.addOperation(partId,name); toast("Операция добавлена к детали"); partPage(partId) }
            }.show()
    }
    private fun dashboardSingleCard(label:String,detail:String,icon:String,action:()->Unit) {
        val card=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(14),dp(12),dp(12),dp(12)); minimumHeight=dp(76)
            background=GradientDrawable().apply{setColor(0xFFFDFEFF.toInt());cornerRadius=dp(18).toFloat();setStroke(dp(1),0xFFC5DAFA.toInt())}
            elevation=dp(2).toFloat(); layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(4),0,dp(4))}
            setOnClickListener{action()}
        }
        card.addView(TextView(this).apply{text=icon;textSize=27f;gravity=android.view.Gravity.CENTER;setTextColor(0xFF1264C5.toInt());layoutParams=LinearLayout.LayoutParams(dp(42),-2)})
        val words=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;layoutParams=LinearLayout.LayoutParams(0,-2,1f);setPadding(dp(8),0,dp(4),0)}
        words.addView(TextView(this).apply{text=label;textSize=16f;maxLines=2;typeface=Typeface.DEFAULT_BOLD;setTextColor(0xFF071D43.toInt())})
        words.addView(TextView(this).apply{text=detail;textSize=12f;maxLines=3;setTextColor(0xFF24446F.toInt());setPadding(0,dp(3),0,0)})
        card.addView(words); card.addView(TextView(this).apply{text="›";textSize=26f;setTextColor(0xFF0D55AC.toInt())})
        root.addView(card)
    }
    // Меню раздела «Операции» в том же карточном стиле, что и раздел «Детали».
    private fun operationsPage() {
        scrollPage(); title("ОПЕРАЦИИ")
        text("Выберите нужный раздел")
        dashboardRow("Привязать к детали операцию","Выбрать деталь и создать для неё операцию",{structurePage()},
            "Созданные операции","Просмотр операций, уже добавленных к деталям",{createdOperationsPage()})
        dashboardSingleCard("Назад","Вернуться на главный экран","‹") { home() }
    }
    // Список всех операций, сгруппированный по деталям-владельцам.
    private fun createdOperationsPage() {
        scrollPage(); title("СОЗДАННЫЕ ОПЕРАЦИИ")
        val parts=db.parts()
        var total=0
        parts.forEach { part ->
            val ops=db.operations(part.id)
            if(ops.isNotEmpty()) {
                title("ДЕТАЛЬ: ${part.code} — ${part.name}")
                ops.forEach { op ->
                    total++
                    val count=db.toolsForOperation(op.id).size
                    btn("⚙  ${op.name}  ·  Инструментов: $count") { operationPage(op.id,part.id) }
                }
            }
        }
        if(total==0) text("Созданных операций пока нет. Используйте «Привязать к детали операцию».")
        btn("Назад") { operationsPage() }
    }
    private fun structurePage(initialPartId:Long=selectedPartId) {
        scrollPage()
        title("ПРИВЯЗАТЬ ОПЕРАЦИЮ К ДЕТАЛИ")
        text("Порядок работы: 1. Выберите деталь. 2. Создайте операцию. 3. Откройте операцию и назначьте инструменты из общей базы.")
        val parts=db.parts()
        if(parts.isEmpty()) {
            text("Сначала создайте хотя бы одну деталь.")
            btn("＋ Создать деталь") { partsPage() }
            return
        }
        searchPicker("Поиск детали по артикулу или названию",parts,{"${it.code} — ${it.name}"}) { p -> selectedPartId=p.id; structurePage(p.id) }
        val index=parts.indexOfFirst { it.id==initialPartId }.let { if(it>=0) it else 0 }
        val part=parts[index]
        selectedPartId=part.id
        title("Операции детали: ${part.code}")
        btn("＋ Создать операцию для выбранной детали") { addOperationDialog(part.id) }
        btn("Импорт операций из Excel") { importOperations(part.id) }
        val ops=db.operations(part.id)
        if(ops.isEmpty()) text("Для этой детали пока нет операций.")
        ops.forEach { op ->
            val count=db.toolsForOperation(op.id).size
            btn("⚙  ${op.name}  ·  Инструментов: $count  ·  Открыть") { operationPage(op.id,part.id) }
        }
        btn("＋ Создать новую деталь") { partsPage() }
        btn("Главное меню") { home() }
    }
    private fun operationPage(opId: Long, partId: Long) {
        selectedOpId=opId
        val op=db.operations(partId).firstOrNull { it.id==opId } ?: return partPage(partId)
        scrollPage()
        title("ОПЕРАЦИЯ: ${op.name}")
        val parentPart=db.parts().firstOrNull{it.id==partId}
        text("Деталь: ${parentPart?.code ?: ""} — ${parentPart?.name ?: ""}")
        btn("＋ Создать карточку инструмента") { createAndAttachTool(opId,partId) }
        btn("Изменить название операции") { editOperationPage(opId,partId) }
        btn("Удалить операцию") { AlertDialog.Builder(this).setTitle("Удалить операцию?").setNegativeButton("Отмена",null).setPositiveButton("Удалить") { _,_ -> db.deleteOperation(opId); partPage(partId) }.show() }

        title("НАЗНАЧЕНИЕ ИНСТРУМЕНТА")
        val available=db.allTools()
        val row=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=android.view.Gravity.TOP
            layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(6),0,dp(6))}
        }
        val left=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            layoutParams=LinearLayout.LayoutParams(0,-2,1.35f).apply{setMargins(0,0,dp(8),0)}
        }
        left.addView(TextView(this).apply{text="Инструмент";textSize=13f;typeface=Typeface.DEFAULT_BOLD;setTextColor(0xFF123B68.toInt())})
        val search=AutoCompleteTextView(this).apply {
            hint="Поиск по артикулу или названию"
            threshold=1
            textSize=14f
            setSingleLine(true)
            setPadding(dp(10),dp(10),dp(8),dp(10))
            setTextColor(Color.BLACK); setHintTextColor(0xFF666666.toInt())
            background=fieldBackground()
        }
        val labels=available.map { "${it.article} — ${it.name} (${it.manufacturer})" }
        search.setAdapter(ArrayAdapter(this,android.R.layout.simple_dropdown_item_1line,labels))
        var selectedTool:Tool?=null
        search.setOnItemClickListener { _,_,position,_ -> selectedTool=available.firstOrNull { it.article+" — "+it.name+" ("+it.manufacturer+")" == search.text.toString() } }
        search.addTextChangedListener(object: android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { selectedTool=null }
            override fun afterTextChanged(s:android.text.Editable?) {}
        })
        left.addView(search,LinearLayout.LayoutParams(-1,dp(54)))
        val right=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            layoutParams=LinearLayout.LayoutParams(0,-2,1f)
        }
        right.addView(TextView(this).apply{text="Стойкость, деталей";textSize=13f;typeface=Typeface.DEFAULT_BOLD;setTextColor(0xFF123B68.toInt())})
        val life=EditText(this).apply {
            hint="Например, 0,33"
            inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            textSize=16f; setSingleLine(true); setPadding(dp(10),dp(10),dp(10),dp(10))
            setTextColor(Color.BLACK); setHintTextColor(0xFF666666.toInt()); background=fieldBackground()
        }
        right.addView(life,LinearLayout.LayoutParams(-1,dp(54)))
        row.addView(left); row.addView(right); root.addView(row)
        btn("＋ Назначить инструмент операции") {
            if(available.isEmpty()) toast("Сначала создайте карточку инструмента в общей базе")
            else {
                val selected=selectedTool
                val durability=parseLife(life.text.toString())
                if(selected==null) toast("Выберите инструмент из результатов поиска")
                else if(durability==null) toast("Укажите стойкость больше нуля, например 0,33")
                else {
                    db.attachToolToOperation(opId,selected.id,durability)
                    toast("Инструмент назначен операции")
                    operationPage(opId,partId)
                }
            }
        }
        title("ИНСТРУМЕНТЫ В ОПЕРАЦИИ")
        val assigned=db.toolsForOperation(opId)
        if(assigned.isEmpty()) text("Инструменты ещё не назначены.")
        assigned.forEachIndexed { index,t ->
            val card=LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL
                setPadding(dp(12),dp(10),dp(12),dp(10))
                background=GradientDrawable().apply { setColor(Color.WHITE); cornerRadius=dp(12).toFloat(); setStroke(dp(1),0xFFC5DAFA.toInt()) }
                layoutParams=LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,dp(4),0,dp(4)) }
            }
            card.addView(TextView(this).apply {
                text="${index+1}. ${t.article} — ${t.name}\n${t.manufacturer}"
                textSize=14f; setTextColor(0xFF102E52.toInt()); setPadding(0,0,0,dp(6))
            })
            val controls=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL }
            val lifeField=EditText(this).apply {
                hint="Стойкость, деталей"; inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                setText(formatLife(t.durability)); textSize=16f; setSingleLine(true); setPadding(dp(10),dp(6),dp(10),dp(6))
                setTextColor(Color.BLACK); setHintTextColor(0xFF666666.toInt()); background=fieldBackground()
            }
            controls.addView(lifeField,LinearLayout.LayoutParams(0,dp(52),1f).apply { setMargins(0,0,dp(8),0) })
            controls.addView(Button(this).apply {
                text="✓"; contentDescription="Сохранить стойкость"; textSize=20f; isAllCaps=false
                setTextColor(Color.WHITE); background=GradientDrawable().apply { setColor(0xFF1976D2.toInt()); cornerRadius=dp(8).toFloat() }
                layoutParams=LinearLayout.LayoutParams(dp(54),dp(50)).apply { setMargins(0,0,dp(6),0) }
                setOnClickListener {
                    val d=parseLife(lifeField.text.toString())
                    if(d==null) toast("Стойкость должна быть больше нуля, например 0,33")
                    else { db.setOperationToolDurability(opId,t.id,d); toast("Стойкость сохранена"); operationPage(opId,partId) }
                }
            })
            controls.addView(Button(this).apply {
                text="🗑"; contentDescription="Удалить инструмент из операции"; textSize=18f; isAllCaps=false
                setTextColor(Color.WHITE); background=GradientDrawable().apply { setColor(0xFFC62828.toInt()); cornerRadius=dp(8).toFloat() }
                layoutParams=LinearLayout.LayoutParams(dp(54),dp(50))
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity).setTitle("Убрать инструмент из операции?")
                        .setMessage("${t.article} — ${t.name}. Карточка инструмента останется в общей базе.")
                        .setNegativeButton("Отмена",null)
                        .setPositiveButton("Удалить") { _,_ -> db.detachToolFromOperation(opId,t.id); operationPage(opId,partId) }.show()
                }
            })
            card.addView(controls)
            root.addView(card)
        }
        btn("Открыть общую базу инструментов") { toolLibraryBack = { operationPage(opId,partId) }; toolLibraryPage() }
        btn("Назад к детали") { partPage(partId) }
    }
    // Первый уровень раздела «Инструменты»: карточки в том же стиле, что и главное меню.
    private fun toolsPage() {
        scrollPage(); title("ИНСТРУМЕНТЫ")
        text("Выберите нужный раздел")
        dashboardRow("Создать карточку инструмента","Добавить новый инструмент в общий каталог",{toolFormBack = { toolsPage() }; editToolPage(null)},
            "База инструментов","Просмотр, поиск и редактирование карточек",{toolLibraryBack = { toolsPage() }; toolLibraryPage()})
        dashboardSingleCard("Назад","Вернуться на главный экран","⌂") { home() }
    }
    // База инструментов с фильтрацией по мере ввода.
    private fun toolLibraryPage() {
        scrollPage(); title("БАЗА ИНСТРУМЕНТОВ")
        val query=input("Поиск по артикулу, наименованию или производителю")
        val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        root.addView(results)
        fun render(term:String) {
            results.removeAllViews()
            val all=db.allTools()
            val q=term.trim()
            val found=if(q.isBlank()) all else all.filter {
                it.article.contains(q,true) || it.name.contains(q,true) ||
                    it.manufacturer.contains(q,true) || it.designation.contains(q,true)
            }
            results.addView(TextView(this).apply {
                text="Карточки: ${found.size}"; textSize=17f; typeface=Typeface.DEFAULT_BOLD
                setTextColor(0xFF123B68.toInt()); setPadding(4,dp(12),4,dp(8))
            })
            if(found.isEmpty()) {
                results.addView(TextView(this).apply {
                    text=if(q.isBlank()) "В базе пока нет инструментов." else "По запросу «$q» ничего не найдено."
                    textSize=14f; setTextColor(0xFF31566A.toInt()); setPadding(dp(8),dp(8),dp(8),dp(8))
                })
            }
            found.forEach { t ->
                results.addView(Button(this).apply {
                    text="${t.article} — ${t.name} (${t.manufacturer})"; textSize=15f; isAllCaps=false
                    setTextColor(0xFF073B45.toInt())
                    background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(0xFF73D6D0.toInt(),0xFF42BDB6.toInt())).apply { cornerRadius=dp(14).toFloat() }
                    setPadding(dp(16),dp(14),dp(16),dp(14))
                    layoutParams=LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,dp(5),0,dp(5)) }
                    setOnClickListener { toolCardPage(t.id) }
                })
            }
        }
        query.addTextChangedListener(object:android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { render(s?.toString().orEmpty()) }
            override fun afterTextChanged(s:android.text.Editable?) {}
        })
        btn("Показать все инструменты") { query.setText(""); render("") }
        btn("Импортировать список инструментов из Excel") { importToolCatalog() }
        render("")
        btn("Назад") { (toolLibraryBack ?: { toolsPage() }).invoke() }
    }
    private fun createAndAttachTool(opId:Long,partId:Long) {
        scrollPage()
        title("НОВАЯ КАРТОЧКА ИНСТРУМЕНТА")
        val name=input("Наименование инструмента")
        val article=input("Артикул")
        val maker=input("Производитель (необязательно)")
        val designation=input("Бухгалтерский артикул")
        val note=input("Техническая информация (необязательно)")
        btn("Сохранить карточку") {
            if(name.text.isBlank() || article.text.isBlank()) {
                toast("Заполните наименование и артикул")
            } else {
                db.saveTool(null,name.text.toString(),1,maker.text.toString(),article.text.toString(),designation.text.toString(),note.text.toString())
                toast("Карточка сохранена. Теперь выберите инструмент и задайте стойкость в операции.")
                operationPage(opId,partId)
            }
        }
        btn("Отмена") { operationPage(opId,partId) }
    }
    private fun chooseToolForOperation(opId:Long,partId:Long) {
        val items=db.allTools()
        if(items.isEmpty()) { toast("Общая база пока пуста. Сначала создайте карточку."); toolLibraryPage(); return }
        val labels=items.map { "${it.article} — ${it.name} (${it.manufacturer})" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Выберите инструмент из общей базы").setItems(labels) { _,which ->
            val selected=items[which]
            val field=EditText(this).apply { inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; setText(formatLife(selected.durability)); hint="Стойкость, деталей на инструмент"; setTextColor(Color.BLACK); background=fieldBackground() }
            AlertDialog.Builder(this).setTitle("Назначить стойкость").setMessage("${selected.article} — ${selected.name}")
                .setView(field).setPositiveButton("Привязать") { _,_ ->
                    val life=parseLife(field.text.toString())
                    if(life==null) toast("Стойкость должна быть больше нуля") else {
                        db.attachToolToOperation(opId,selected.id,life)
                        toast("Инструмент привязан; стойкость назначена для этой операции")
                        operationPage(opId,partId)
                    }
                }.setNegativeButton("Отмена",null).show()
        }.setNegativeButton("Отмена",null).show()
    }
    private fun editToolPage(toolId:Long?) {
        val old=toolId?.let { db.toolById(it) }
        if(old!=null) toolFormBack = { toolCardPage(old.id) }
        scrollPage(); title(if(old==null) "Новая карточка инструмента" else "Изменить карточку инструмента")
        val name=input("Наименование инструмента").apply { setText(old?.name ?: "") }
        val article=input("Артикул инструмента").apply { setText(old?.article ?: "") }
        val maker=input("Производитель (необязательно)").apply { setText(old?.manufacturer ?: "") }
        val designation=input("Бухгалтерский артикул").apply { setText(old?.designation ?: "") }
        val note=input("Техническая информация / примечание").apply { setText(old?.note ?: "") }
        btn("Сохранить карточку") {
            if(name.text.isBlank() || article.text.isBlank()) toast("Заполните наименование и артикул")
            else {
                val id=db.saveTool(toolId,name.text.toString(),1,maker.text.toString(),article.text.toString(),designation.text.toString(),note.text.toString())
                toast("Карточка сохранена")
                toolCardPage(id)
            }
        }
        btn("Назад") { (toolFormBack ?: if(old!=null) ({ toolCardPage(old.id) }) else ({ toolsPage() })).invoke() }
    }
    private fun toolSearchPage() {
        scrollPage(); title("Поиск инструмента по артикулу")
        val query=input("Введите полный артикул или его часть")
        btn("Найти") {
            val q=query.text.toString().trim()
            if(q.isEmpty()) toast("Введите артикул для поиска") else showToolSearchResults(q)
        }
        btn("Назад") { home() }
    }
    private fun showToolSearchResults(query:String) {
        scrollPage(); title("Результаты поиска: $query")
        val found=db.searchToolsByArticle(query)
        if(found.isEmpty()) text("Инструменты с таким артикулом не найдены.")
        found.forEach { t ->
            btn("${t.article} — ${t.name} (${t.manufacturer})") { toolCardPage(t.id) }
            text("Бухгалтерский артикул: ${t.designation}")
            db.toolUsages(t.id).forEach { u -> text("Применение: ${u.partCode} — ${u.partName}; операция: ${u.operationName}") }
        }
        btn("Новый поиск") { toolSearchPage() }
        btn("Главное меню") { home() }
    }
    private fun toolCardPage(toolId:Long) {
        val t=db.toolById(toolId) ?: return toolSearchPage()
        scrollPage(); title("Карточка инструмента")
        text("Наименование: ${t.name}")
        text("Артикул: ${t.article}")
        if(t.manufacturer.isNotBlank()) text("Производитель: ${t.manufacturer}")
        text("Бухгалтерский артикул: ${t.designation}")
        
        if(t.note.isNotBlank()) text("Примечание: ${t.note}")
        btn("Редактировать карточку") { editToolPage(toolId) }
        btn("Удалить карточку инструмента") {
            AlertDialog.Builder(this).setTitle("Удалить инструмент?")
                .setMessage("Инструмент будет удалён из общей базы и из всех операций.")
                .setNegativeButton("Отмена",null).setPositiveButton("Удалить") { _,_ -> db.deleteTool(toolId); toolLibraryPage() }.show()
        }
        title("Все места применения")
        val usages=db.toolUsages(toolId)
        if(usages.isEmpty()) text("Места применения не найдены.")
        usages.forEach { u ->
            btn("Деталь ${u.partCode} — ${u.partName}; операция ${u.operationName}") { partPage(u.partId); operationPage(u.operationId,u.partId) }
        }
        btn("К результатам поиска") { showToolSearchResults(t.article) }
        btn("Общая база инструментов") { toolLibraryPage() }
        btn("Главное меню") { home() }
    }
    private fun warehousePage() {
        scrollPage(); title("Склад")
        text("Создавайте отдельные склады и ведите остатки инструмента по каждому из них.")
        btn("Создать склад") {
            val field=EditText(this).apply { hint="Например, Склад 1"; setSingleLine(true) }
            AlertDialog.Builder(this).setTitle("Новый склад").setView(field)
                .setNegativeButton("Отмена",null).setPositiveButton("Создать") { _,_ ->
                    val name=field.text.toString().trim()
                    if(name.isBlank()) toast("Введите название склада")
                    else try { db.createWarehouse(name); warehousePage() } catch(e:Exception) { toast("Склад с таким названием уже существует") }
                }.show()
        }
        val warehouses=db.warehouses()
        if(warehouses.isEmpty()) text("Складов пока нет. Создайте первый склад.")
        warehouses.forEach { w ->
            val card=LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; setPadding(dp(14),dp(12),dp(14),dp(12))
                background=GradientDrawable().apply { setColor(Color.WHITE); cornerRadius=dp(14).toFloat(); setStroke(dp(1),0xFFB7D7E8.toInt()) }
                layoutParams=LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,dp(5),0,dp(5)) }
            }
            card.addView(TextView(this).apply { text=w.name; textSize=18f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFF075B64.toInt()) })
            val count=db.warehouseStock(w.id).sumOf { it.quantity }
            card.addView(TextView(this).apply { text="Позиций: ${db.warehouseStock(w.id).size} · Всего единиц: $count"; textSize=13f; setTextColor(0xFF31566A.toInt()); setPadding(0,dp(4),0,dp(6)) })
            card.addView(Button(this).apply { text="Открыть склад"; isAllCaps=false; setOnClickListener { warehouseDetailPage(w.id) } })
            card.addView(Button(this).apply { text="Удалить склад"; isAllCaps=false; setOnClickListener {
                AlertDialog.Builder(this@MainActivity).setTitle("Удалить склад?")
                    .setMessage("Остатки этого склада будут удалены.")
                    .setNegativeButton("Отмена",null).setPositiveButton("Удалить") { _,_ -> db.deleteWarehouse(w.id); warehousePage() }.show()
            } })
            root.addView(card)
        }
        btn("Назад") { home() }
    }
    private fun warehouseDetailPage(warehouseId:Long) {
        val warehouse=db.warehouses().firstOrNull { it.id==warehouseId } ?: return warehousePage()
        scrollPage(); title(warehouse.name)
        btn("Добавить инструмент из общей базы") {
            val tools=db.allTools()
            if(tools.isEmpty()) toast("Сначала создайте карточки инструментов")
            else {
                scrollPage(); title("Добавить инструмент на склад")
                var selectedTool:Tool?=null
                val selectedLabel=TextView(this).apply {
                    text="Инструмент не выбран"; textSize=14f; setTextColor(0xFF075B64.toInt())
                    setPadding(dp(10),dp(8),dp(10),dp(8))
                    background=GradientDrawable().apply { setColor(0xFFE6FAF8.toInt()); cornerRadius=dp(8).toFloat(); setStroke(dp(1),0xFF65C8C0.toInt()) }
                }
                root.addView(selectedLabel)
                searchPicker("Поиск по артикулу или названию",tools,{"${it.article} — ${it.name} (${it.manufacturer})"}) { tool ->
                    selectedTool=tool
                    selectedLabel.text="Выбран: ${tool.article} — ${tool.name}"
                    toast("Инструмент выбран. Укажите количество и нажмите «Добавить выбранный инструмент».")
                }
                val amount=input("Количество для добавления",true)
                btn("Добавить выбранный инструмент") {
                    val tool=selectedTool
                    val qty=amount.text.toString().toIntOrNull() ?: 0
                    if(tool==null) toast("Сначала выберите инструмент из результатов поиска")
                    else if(qty<=0) toast("Введите количество больше нуля")
                    else try {
                        db.changeStock(warehouseId,tool.id,qty)
                        toast("Инструмент добавлен на склад")
                        warehouseDetailPage(warehouseId)
                    } catch(e:Exception) { toast(e.message ?: "Не удалось добавить инструмент на склад") }
                }
                btn("Назад") { warehouseDetailPage(warehouseId) }
            }
        }
        val stocks=db.warehouseStock(warehouseId)
        if(stocks.isEmpty()) text("На складе пока нет инструментов.")
        stocks.forEach { stock ->
            val tool=db.toolById(stock.toolId) ?: return@forEach
            val card=LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; setPadding(dp(12),dp(10),dp(12),dp(10))
                background=GradientDrawable().apply { setColor(0xFFE6FAF8.toInt()); cornerRadius=dp(12).toFloat(); setStroke(dp(1),0xFF65C8C0.toInt()) }
                layoutParams=LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,dp(5),0,dp(5)) }
            }
            card.addView(TextView(this).apply { text="${tool.article} — ${tool.name}"; textSize=15f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFF07545B.toInt()) })
            card.addView(TextView(this).apply { text="Производитель: ${tool.manufacturer}\nКоличество: ${stock.quantity} шт."; textSize=14f; setTextColor(0xFF174B50.toInt()); setPadding(0,dp(4),0,dp(5)) })
            val actions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            actions.addView(Button(this@MainActivity).apply { text="+ Пополнить"; isAllCaps=false; layoutParams=LinearLayout.LayoutParams(0,-2,1f); setOnClickListener { changeWarehouseStockDialog(warehouseId,tool.id,true) } })
            actions.addView(Button(this@MainActivity).apply { text="− Списать"; isAllCaps=false; layoutParams=LinearLayout.LayoutParams(0,-2,1f); setOnClickListener { changeWarehouseStockDialog(warehouseId,tool.id,false) } })
            card.addView(actions); root.addView(card)
        }
        btn("Назад к складам") { warehousePage() }
    }
    private fun changeWarehouseStockDialog(warehouseId:Long,toolId:Long,add:Boolean) {
        val field=EditText(this).apply { hint="Количество"; inputType=android.text.InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(this).setTitle(if(add) "Пополнить остаток" else "Списать со склада").setView(field)
            .setNegativeButton("Отмена",null).setPositiveButton(if(add) "Пополнить" else "Списать") { _,_ ->
                val qty=field.text.toString().toIntOrNull() ?: 0
                if(qty<=0) toast("Введите количество больше нуля")
                else try { db.changeStock(warehouseId,toolId,if(add) qty else -qty); warehouseDetailPage(warehouseId) }
                catch(e:Exception) { toast(e.message ?: "Не удалось изменить остаток") }
            }.show()
    }
    private fun issueCalculationPage() {
        scrollPage(); title("Расчёт выдачи инструмента")
        text("Выберите деталь и операцию через поиск, укажите количество деталей. Формула: количество деталей × стойкость × 1,10.")
        val parts=db.parts()
        if(parts.isEmpty()) { text("Сначала добавьте детали и назначьте инструменты."); btn("Открыть базу деталей") { partsPage() }; return }
        searchPicker("Поиск детали по артикулу или названию",parts,{"${it.code} — ${it.name}"}) { p -> issueCalculationSelectedPart(p.id) }
        btn("Главное меню") { home() }
    }
    private fun issueCalculationSelectedPart(partId:Long) {
        val part=db.parts().firstOrNull { it.id==partId } ?: return issueCalculationPage()
        scrollPage(); title("Расчёт выдачи инструмента")
        text("Деталь: ${part.code} — ${part.name}")
        val ops=db.operations(part.id)
        if(ops.isEmpty()) { text("У этой детали пока нет операций."); btn("Назад") { issueCalculationPage() }; return }
        searchPicker("Поиск операции по номеру или названию",ops,{it.name}) { op -> issueCalculationSelectedOperation(part,op) }
        btn("Выбрать другую деталь") { issueCalculationPage() }
    }
    private fun issueCalculationSelectedOperation(part:Part,op:Operation) {
        scrollPage(); title("Расчёт выдачи инструмента")
        text("Деталь: ${part.code} — ${part.name}\nОперация: ${op.name}")
        val quantity=input("Количество деталей к изготовлению",true)
        val result=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; root.addView(result)
        var tools:List<Tool> = emptyList(); var needs:List<Int> = emptyList()
        btn("Рассчитать потребность") {
            val q=quantity.text.toString().toIntOrNull() ?: 0
            if(q<=0) toast("Введите количество деталей больше нуля")
            else {
                tools=db.toolsForOperation(op.id)
                needs=tools.map { ceil(q.toDouble()*it.durability*1.10).toInt() }
                result.removeAllViews()
                if(tools.isEmpty()) result.addView(TextView(this).apply { text="Для операции не назначены инструменты."; setTextColor(Color.RED) })
                else {
                    var total=0
                    tools.forEachIndexed { index,t ->
                        val need=needs[index]; total+=need
                        val stockRows=db.stockForTool(t.id)
                        val stockText=if(stockRows.isEmpty()) "На складах: нет данных" else "Остатки по складам:\n"+stockRows.joinToString("\n") { "${it.warehouseName}: ${it.quantity} шт." }+"\nВсего на складах: ${db.totalStock(t.id)} шт."
                        result.addView(TextView(this).apply {
                            text="${t.article} — ${t.name}\nСтойкость: ${formatLife(t.durability)}\nКоличество к выдаче: $need шт.\n$stockText"
                            textSize=15f; setTextColor(0xFF102E52.toInt()); setPadding(dp(12),dp(12),dp(12),dp(12))
                            background=GradientDrawable().apply { setColor(Color.WHITE); cornerRadius=dp(12).toFloat(); setStroke(dp(1),0xFFD0DFF2.toInt()) }
                            layoutParams=LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,dp(4),0,dp(4)) }
                        })
                    }
                    result.addView(TextView(this).apply { text="ИТОГО: $total шт."; textSize=18f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFF073B78.toInt()) })
                }
                result.tag=q
            }
        }
        btn("Экспортировать расчёт в Excel") {
            val q=result.tag as? Int
            if(q==null || tools.isEmpty()) toast("Сначала выполните расчёт")
            else exportIssueCalculation(part,op,q,tools,needs)
        }
        btn("Выбрать другую операцию") { issueCalculationSelectedPart(part.id) }
    }
    private fun exportIssueCalculation(part:Part,op:Operation,quantity:Int,tools:List<Tool>,needs:List<Int>) {
        val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; putExtra(Intent.EXTRA_TITLE,"Расчёт_выдачи_${part.code}.xlsx") }
        pendingExport={ uri -> uri?.let {
            try {
                contentResolver.openOutputStream(it)?.use { out ->
                    val wb=XSSFWorkbook(); val sheet=wb.createSheet("Расчёт выдачи")
                    val headers=listOf("Код детали","Деталь","Операция","Количество деталей","Артикул","Инструмент","Производитель","Стойкость","Формула","Количество к выдаче")
                    headers.forEachIndexed { index,h -> sheet.createRow(0).createCell(index).setCellValue(h) }
                    tools.forEachIndexed { index,t ->
                        val row=sheet.createRow(index+1)
                        row.createCell(0).setCellValue(part.code); row.createCell(1).setCellValue(part.name); row.createCell(2).setCellValue(op.name)
                        row.createCell(3).setCellValue(quantity.toDouble()); row.createCell(4).setCellValue(t.article); row.createCell(5).setCellValue(t.name)
                        row.createCell(6).setCellValue(t.manufacturer); row.createCell(7).setCellValue(t.durability)
                        row.createCell(8).setCellValue("$quantity × ${formatLife(t.durability)} × 1,10"); row.createCell(9).setCellValue(needs[index].toDouble())
                    }
                    headers.indices.forEach { sheet.setColumnWidth(it,5200) }; wb.write(out); wb.close()
                }
                toast("Расчёт выгружен в Excel")
            } catch(e:Exception) { toast("Ошибка экспорта: ${e.message}") }
        } }
        startActivityForResult(i,createExcelCode)
    }
    private fun orderPage() {
        scrollPage(); title("Производственные заказы")
        val orderName=input("Название заказа / номер заказа")
        btn("Создать заказ") {
            if(orderName.text.isBlank()) toast("Введите название заказа")
            else { activeOrderId=db.createOrder(orderName.text.toString()); addPartsToOrder() }
        }
        title("Сохранённые заказы")
        db.orders().forEach { order ->
            btn(order.second) { activeOrderId=order.first; addPartsToOrder() }
            btn("Удалить заказ: ${order.second}") {
                AlertDialog.Builder(this).setTitle("Удалить заказ?").setNegativeButton("Отмена",null)
                    .setPositiveButton("Удалить") { _,_ -> db.deleteOrder(order.first); orderPage() }.show()
            }
        }
        btn("Назад") { home() }
    }
    private fun addPartsToOrder() {
        scrollPage(); title("Состав заказа")
        text("Добавляйте детали по очереди. Для каждой детали укажите количество.")
        val parts=db.parts()
        if(parts.isEmpty()) { text("Сначала создайте детали в базе."); btn("К базе деталей") { partsPage() }; return }
        val spinner=Spinner(this)
        spinner.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,parts.map{"${it.code} — ${it.name}"})
        root.addView(spinner)
        val qty=input("Количество деталей в заказе",true)
        btn("Добавить выбранную деталь в заказ") {
            val q=qty.text.toString().toIntOrNull() ?: 0
            if(q<=0) toast("Количество должно быть больше нуля")
            else { db.addOrderPart(activeOrderId,parts[spinner.selectedItemPosition].id,q); toast("Деталь добавлена"); addPartsToOrder() }
        }
        text("Уже добавлено:")
        db.orderItems(activeOrderId).forEach { item ->
            val p=parts.firstOrNull{it.id==item.partId}
            if(p!=null) {
                text("${p.code} — ${p.name}: ${item.quantity} шт.")
                btn("Изменить количество: ${p.code}") {
                    val field=EditText(this).apply { inputType=android.text.InputType.TYPE_CLASS_NUMBER; setText(item.quantity.toString()); setTextColor(Color.BLACK); background=fieldBackground() }
                    AlertDialog.Builder(this).setTitle("Количество деталей").setView(field)
                        .setNegativeButton("Отмена",null).setNeutralButton("Удалить") { _,_ -> db.deleteOrderPart(item.id); addPartsToOrder() }
                        .setPositiveButton("Сохранить") { _,_ -> val q=field.text.toString().toIntOrNull() ?: 0; if(q<=0) toast("Количество должно быть больше нуля") else { db.updateOrderPart(item.id,q); addPartsToOrder() } }.show()
                }
            }
        }
        btn("Рассчитать заказ") { reportPage() }
        btn("Главное меню") { home() }
    }
    private fun reportPage() {
        scrollPage(); title("Расчёт потребности")
        val reserveField=input("Запас, % (по умолчанию 10)",true)
        reserveField.setText("10")
        btn("Пересчитать") {
            reserve=reserveField.text.toString().toIntOrNull() ?: 10
            if(reserve<0) toast("Запас не может быть отрицательным") else showReport()
        }
        showReport()
    }
    private fun showReport() {
        val rows=db.calculate(activeOrderId,reserve)
        val sums=db.summary(rows,reserve)
        text("Подробно по операциям:")
        rows.forEach { text("${it.partCode} — ${it.operation} — ${it.tool}: стойкость ${it.durability}; потребность ${it.reserveNeed} шт.") }
        title("Итог по каждой детали и инструменту")
        sums.forEach { text("${it.partCode} — ${it.article.ifBlank { it.tool }} — ${it.tool} (${it.manufacturer}): ${it.quantity} шт.") }
        btn("Выгрузить расчёт в Excel") { exportReport(rows,sums) }
        btn("К составу заказа") { addPartsToOrder() }
        btn("Главное меню") { home() }
    }
    private fun exportReport(rows: List<NeedRow>, sums: List<SummaryRow>) {
        val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_TITLE,"Расчёт_инструмента.xlsx")
        }
        pendingExport = { uri -> uri?.let { writeWorkbook(it, rows, sums) } }
        startActivityForResult(intent,createExcelCode)
    }
    private fun exportPartTools(partId:Long) {
        val part=db.parts().firstOrNull{it.id==partId} ?: return
        val fileName="Инструменты_${part.code}.xlsx"
        val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_TITLE,fileName)
        }
        pendingExport = { uri -> uri?.let { writePartToolsWorkbook(it,partId) } }
        startActivityForResult(intent,createExcelCode)
    }
    private fun writePartToolsWorkbook(uri:Uri,partId:Long) {
        try {
            val part=db.parts().firstOrNull{it.id==partId} ?: return
            contentResolver.openOutputStream(uri)?.use { out ->
                val wb=XSSFWorkbook()
                val sheet=wb.createSheet("Список инструментов")
                val headers=listOf("№","Код детали","Деталь","Операция","Инструмент","Артикул","Производитель","Бухгалтерский артикул","Стойкость, деталей")
                headers.forEachIndexed { i,value -> sheet.createRow(0).createCell(i).setCellValue(value) }
                var number=1
                db.operations(partId).forEach { op ->
                    db.toolsForOperation(op.id).forEach { tool ->
                        val row=sheet.createRow(number)
                        row.createCell(0).setCellValue(number.toDouble())
                        listOf(part.code,part.name,op.name,tool.name,tool.article,tool.manufacturer,tool.designation).forEachIndexed { i,value -> row.createCell(i+1).setCellValue(value) }
                        row.createCell(8).setCellValue(tool.durability.toDouble())
                        number++
                    }
                }
                for(i in headers.indices) sheet.setColumnWidth(i, if(i==0) 1800 else 5200)
                wb.write(out); wb.close()
            }
            toast("Список инструментов выгружен в Excel")
        } catch(e:Exception) { toast("Ошибка экспорта: ${e.message}") }
    }
    private fun exportDatabase() {
        val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; putExtra(Intent.EXTRA_TITLE,"База_инструментов.xlsx") }
        pendingExport = { uri -> uri?.let { writeDatabaseWorkbook(it) } }
        startActivityForResult(intent,createExcelCode)
    }
    private var pendingExport: ((Uri?)->Unit)? = null
    private fun writeWorkbook(uri: Uri, rows: List<NeedRow>, sums: List<SummaryRow>) {
        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                val wb=XSSFWorkbook()
                val detail=wb.createSheet("По операциям")
                val headers=listOf("Код детали","Деталь","Операция","Инструмент","Артикул","Производитель","Стойкость, деталей","Расчётная потребность с запасом по операции")
                val h=detail.createRow(0); headers.forEachIndexed { i,s -> h.createCell(i).setCellValue(s) }
                rows.forEachIndexed { idx,r -> val row=detail.createRow(idx+1); listOf(r.partCode,r.partName,r.operation,r.tool,r.article,r.manufacturer).forEachIndexed{i,v->row.createCell(i).setCellValue(v)}; row.createCell(6).setCellValue(r.durability.toDouble()); row.createCell(7).setCellValue(r.rawNeed*(1.0+reserve/100.0)) }
                val sum=wb.createSheet("Итог по деталям")
                listOf("Код детали","Деталь","Артикул","Инструмент","Производитель","Количество").forEachIndexed{i,s->sum.createRow(0).createCell(i).setCellValue(s)}
                sums.forEachIndexed { idx,r -> val row=sum.createRow(idx+1); row.createCell(0).setCellValue(r.partCode); row.createCell(1).setCellValue(r.partName); row.createCell(2).setCellValue(r.article); row.createCell(3).setCellValue(r.tool); row.createCell(4).setCellValue(r.manufacturer); row.createCell(5).setCellValue(r.quantity.toDouble()) }
                wb.write(out); wb.close()
            }
            toast("Excel-файл сохранён")
        } catch(e:Exception) { toast("Ошибка экспорта: ${e.message}") }
    }
    private fun writeDatabaseWorkbook(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                val wb=XSSFWorkbook()
                val ps=wb.createSheet("Детали")
                listOf("ID","Код","Наименование","Материал").forEachIndexed{i,s->ps.createRow(0).createCell(i).setCellValue(s)}
                db.parts().forEachIndexed { idx,p -> val r=ps.createRow(idx+1); r.createCell(0).setCellValue(p.id.toDouble()); r.createCell(1).setCellValue(p.code); r.createCell(2).setCellValue(p.name); r.createCell(3).setCellValue(p.material) }
                val operations=wb.createSheet("Операции")
                listOf("Код детали","Деталь","Операция").forEachIndexed{i,s->operations.createRow(0).createCell(i).setCellValue(s)}
                var operationRow=1
                db.parts().forEach { p -> db.operations(p.id).forEach { op ->
                    val r=operations.createRow(operationRow++)
                    r.createCell(0).setCellValue(p.code); r.createCell(1).setCellValue(p.name); r.createCell(2).setCellValue(op.name)
                } }
                val catalog=wb.createSheet("Каталог инструментов")
                listOf("Наименование","Артикул","Производитель","Бухгалтерский артикул","Стойкость по умолчанию","Примечание").forEachIndexed{i,s->catalog.createRow(0).createCell(i).setCellValue(s)}
                db.allTools().forEachIndexed { idx,t -> val r=catalog.createRow(idx+1); listOf(t.name,t.article,t.manufacturer,t.designation).forEachIndexed{i,v->r.createCell(i).setCellValue(v)}; r.createCell(4).setCellValue(t.durability.toDouble()); r.createCell(5).setCellValue(t.note) }
                val os=wb.createSheet("Инструменты")
                listOf("Код детали","Деталь","Операция","Наименование инструмента","Артикул","Производитель","Бухгалтерский артикул","Стойкость, деталей","Примечание").forEachIndexed{i,s->os.createRow(0).createCell(i).setCellValue(s)}
                var rowNum=1
                db.parts().forEach { p -> db.operations(p.id).forEach { op ->
                    db.toolsForOperation(op.id).forEach { t ->
                        val r=os.createRow(rowNum++)
                        listOf(p.code,p.name,op.name,t.name,t.article,t.manufacturer,t.designation).forEachIndexed { i,v -> r.createCell(i).setCellValue(v) }
                        r.createCell(7).setCellValue(t.durability.toDouble()); r.createCell(8).setCellValue(t.note)
                    }
                } }
                wb.write(out); wb.close()
            }; toast("База выгружена в Excel")
        } catch(e:Exception) { toast("Ошибка экспорта: ${e.message}") }
    }
    private fun importToolCatalog() {
        AlertDialog.Builder(this).setTitle("Импорт списка инструментов")
            .setMessage("Карточки будут добавлены в общую базу без удаления существующих данных. Выберите Excel с колонками: наименование, артикул, производитель, бухгалтерский артикул, примечание.")
            .setNegativeButton("Отмена",null).setPositiveButton("Выбрать Excel") { _,_ ->
                val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
                startActivityForResult(i,importToolsCode)
            }.show()
    }
    private fun importToolCatalogWorkbook(uri:Uri) {
        try {
            val wb=contentResolver.openInputStream(uri)?.use { XSSFWorkbook(it) } ?: throw IllegalStateException("Не удалось открыть файл")
            val sheet=wb.getSheet("Каталог инструментов") ?: wb.getSheetAt(0)
            if(sheet.lastRowNum<1) throw IllegalArgumentException("В файле нет строк с инструментами")
            val fmt=org.apache.poi.ss.usermodel.DataFormatter()
            fun v(row:org.apache.poi.ss.usermodel.Row?,n:Int)=fmt.formatCellValue(row?.getCell(n)).trim()
            fun norm(s:String)=s.lowercase().replace("ё","е").replace(Regex("[^a-zа-я0-9]"),"")
            val header=sheet.getRow(0)
            val map=(0..(header?.lastCellNum?.toInt()?.minus(1) ?: 5)).associateBy { norm(v(header,it)) }
            fun col(fallback:Int,vararg names:String)=names.firstNotNullOfOrNull { map[it] } ?: fallback
            val n=col(0,"наименование","наименованиеинструмента","инструмент","name","tool")
            val a=col(1,"артикул","article"); val maker=col(2,"производитель","manufacturer","maker")
            val d=col(3,"бухгалтерскийартикул","обозначение","designation"); val note=col(5,"примечание","техническаяинформация","note")
            var count=0; var skipped=0
            for(rowIndex in 1..sheet.lastRowNum) {
                val row=sheet.getRow(rowIndex) ?: continue
                val name=v(row,n); val article=v(row,a)
                if(name.isBlank()||article.isBlank()) { skipped++; continue }
                db.saveTool(null,name,1,v(row,maker),article,v(row,d),v(row,note)); count++
            }
            wb.close(); toast("Импорт завершён: добавлено/обновлено $count; пропущено $skipped"); toolLibraryPage()
        } catch(e:Exception) { toast("Ошибка импорта Excel: ${e.message}") }
    }
    private fun importParts() {
        AlertDialog.Builder(this).setTitle("Импорт деталей из Excel")
            .setMessage("Выберите .xlsx с листом «Детали». Колонки: Код (или Обозначение), Наименование, Материал. Совпадающие коды будут обновлены, новые детали добавлены. Остальные данные не удаляются.")
            .setNegativeButton("Отмена",null).setPositiveButton("Выбрать Excel") { _,_ ->
                val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
                startActivityForResult(i,importPartsCode)
            }.show()
    }
    private fun importOperations(partId:Long) {
        importOperationsPartId=partId
        val part=db.parts().firstOrNull{it.id==partId} ?: return
        AlertDialog.Builder(this).setTitle("Импорт операций")
            .setMessage("Операции будут добавлены к детали «${part.code} — ${part.name}». Файл .xlsx: лист «Операции», колонки Код детали, Деталь, Операция. Для файла только с названиями операций достаточно колонки Операция. Повторяющиеся операции пропускаются.")
            .setNegativeButton("Отмена",null).setPositiveButton("Выбрать Excel") { _,_ ->
                val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
                startActivityForResult(i,importOperationsCode)
            }.show()
    }
    private fun importPartsWorkbook(uri:Uri) {
        try {
            val wb=contentResolver.openInputStream(uri)?.use { XSSFWorkbook(it) } ?: throw IllegalStateException("Не удалось открыть файл")
            val sheet=wb.getSheet("Детали") ?: wb.getSheetAt(0)
            if(sheet.lastRowNum<1) throw IllegalArgumentException("На листе нет строк с деталями")
            val fmt=org.apache.poi.ss.usermodel.DataFormatter()
            fun v(row:org.apache.poi.ss.usermodel.Row?,i:Int)=fmt.formatCellValue(row?.getCell(i)).trim()
            fun norm(s:String)=s.lowercase().replace("ё","е").replace(Regex("[^a-zа-я0-9]"),"")
            val header=sheet.getRow(0)
            val map=(0..((header?.lastCellNum?.toInt() ?: 3)-1).coerceAtLeast(0)).associateBy{norm(v(header,it))}
            fun col(fallback:Int,vararg names:String)=names.firstNotNullOfOrNull{map[it]} ?: fallback
            val codeCol=col(0,"код","обозначение","коддетали","артикул","partcode","code")
            val nameCol=col(1,"наименование","названиедетали","деталь","partname","name")
            val materialCol=col(2,"материал","material")
            var added=0; var updated=0; var skipped=0
            for(i in 1..sheet.lastRowNum) {
                val row=sheet.getRow(i) ?: continue
                val code=v(row,codeCol); val name=v(row,nameCol); val material=v(row,materialCol)
                if(code.isBlank() || name.isBlank()) { skipped++; continue }
                val existing=db.parts().firstOrNull{it.code.equals(code,true)}
                if(existing==null) { db.addPart(code,name,material); added++ }
                else { db.updatePart(existing.id,code,name,material); updated++ }
            }
            wb.close()
            toast("Импорт деталей завершён: добавлено $added, обновлено $updated, пропущено $skipped")
            partsListPage()
        } catch(e:Exception) { toast("Ошибка импорта деталей: ${e.message}") }
    }
    private fun importOperationsWorkbook(uri:Uri,partId:Long) {
        try {
            val part=db.parts().firstOrNull{it.id==partId} ?: throw IllegalStateException("Деталь не найдена")
            val wb=contentResolver.openInputStream(uri)?.use { XSSFWorkbook(it) } ?: throw IllegalStateException("Не удалось открыть файл")
            val sheet=wb.getSheet("Операции") ?: wb.getSheet("Инструменты")
                ?: throw IllegalArgumentException("Нет листа «Операции»")
            if(sheet.lastRowNum<1) throw IllegalArgumentException("На листе нет операций")
            val fmt=org.apache.poi.ss.usermodel.DataFormatter()
            fun v(row:org.apache.poi.ss.usermodel.Row?,i:Int)=fmt.formatCellValue(row?.getCell(i)).trim()
            fun norm(s:String)=s.lowercase().replace("ё","е").replace(Regex("[^a-zа-я0-9]"),"")
            val header=sheet.getRow(0)
            val map=(0..((header?.lastCellNum?.toInt() ?: 3)-1).coerceAtLeast(0)).associateBy{norm(v(header,it))}
            val fallbackOperation=if(sheet.sheetName=="Инструменты") 2 else 0
            fun col(fallback:Int,vararg names:String)=names.firstNotNullOfOrNull{map[it]} ?: fallback
            val codeCol=listOf("коддетали","код","обозначение","partcode","code").firstNotNullOfOrNull{map[it]} ?: -1
            val operationCol=col(fallbackOperation,"операция","названиеоперации","наименованиеоперации","operation","operationname")
            var added=0; var skipped=0; var otherPart=0
            val known=db.operations(partId).map{it.name.trim().lowercase()}.toMutableSet()
            for(i in 1..sheet.lastRowNum) {
                val row=sheet.getRow(i) ?: continue
                val code=if(codeCol>=0) v(row,codeCol) else ""
                if(code.isNotBlank() && !code.equals(part.code,true)) { otherPart++; continue }
                val name=v(row,operationCol)
                if(name.isBlank()) { skipped++; continue }
                if(known.add(name.trim().lowercase())) { db.addOperation(partId,name); added++ } else skipped++
            }
            wb.close()
            toast("Импорт операций завершён: добавлено $added, повторов/пустых строк $skipped, других деталей $otherPart")
            partPage(partId)
        } catch(e:Exception) { toast("Ошибка импорта операций: ${e.message}") }
    }
    private fun importDatabase() {
        AlertDialog.Builder(this).setTitle("Импорт базы из Excel")
            .setMessage("Импорт заменит текущую базу данными из выбранной книги. Перед импортом сохраните резервную копию.")
            .setNegativeButton("Отмена",null).setPositiveButton("Выбрать файл") { _,_ ->
                val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
                startActivityForResult(i,importExcelCode)
            }.show()
    }
    private fun importWorkbook(uri:Uri) {
        try {
            val workbook=contentResolver.openInputStream(uri)?.use { XSSFWorkbook(it) } ?: throw IllegalStateException("Не удалось открыть файл")
            fun value(row:org.apache.poi.ss.usermodel.Row?,index:Int):String {
                val cell=row?.getCell(index) ?: return ""
                return org.apache.poi.ss.usermodel.DataFormatter().formatCellValue(cell).trim()
            }
            fun number(s:String)=s.replace(',','.').toDoubleOrNull()?.takeIf{it>0.0} ?: 1.0
            data class ImportTool(val name:String,val article:String,val maker:String,val designation:String,val durability:Double,val note:String) {
                fun key()=listOf(article.trim().lowercase(),maker.trim().lowercase(),designation.trim().lowercase(),name.trim().lowercase()).joinToString("|")
            }
            data class ImportAssignment(val partCode:String,val partName:String,val operation:String,val tool:ImportTool)
            val ps=workbook.getSheet("Детали") ?: throw IllegalArgumentException("Нет листа «Детали»")
            val importedParts=linkedMapOf<String,String>()
            for(i in 1..ps.lastRowNum) {
                val row=ps.getRow(i) ?: continue
                val code=value(row,1); val name=value(row,2)
                if(code.isNotBlank() && name.isNotBlank()) importedParts[code]=name
            }
            if(importedParts.isEmpty()) throw IllegalArgumentException("В файле нет деталей")
            val tools=linkedMapOf<String,ImportTool>()
            val cs=workbook.getSheet("Каталог инструментов")
            if(cs!=null) for(i in 1..cs.lastRowNum) {
                val row=cs.getRow(i) ?: continue
                val t=ImportTool(value(row,0),value(row,1),value(row,2),value(row,3),number(value(row,4)),value(row,5))
                if(t.name.isNotBlank()) tools[t.key()]=t
            }
            val assignments=mutableListOf<ImportAssignment>()
            val asheet=workbook.getSheet("Инструменты")
            if(asheet!=null) for(i in 1..asheet.lastRowNum) {
                val row=asheet.getRow(i) ?: continue
                val code=value(row,0); val partName=value(row,1); val op=value(row,2)
                val t=ImportTool(value(row,3),value(row,4),value(row,5),value(row,6),number(value(row,7)),value(row,8))
                if(code.isNotBlank() && op.isNotBlank() && t.name.isNotBlank()) {
                    if(code !in importedParts) importedParts[code]=partName.ifBlank{code}
                    if(!tools.containsKey(t.key())) tools[t.key()]=t
                    assignments+=ImportAssignment(code,partName,op,t)
                }
            }
            workbook.close()
            db.clearAllData()
            val partIds=mutableMapOf<String,Long>()
            importedParts.forEach { (code,name) -> db.addPart(code,name,value(ps.getRow((1..ps.lastRowNum).firstOrNull { value(ps.getRow(it),1)==code } ?: 1),3)); partIds[code]=db.parts().first{it.code==code}.id }
            val toolIds=mutableMapOf<String,Long>()
            tools.forEach { (key,t) -> toolIds[key]=db.saveTool(null,t.name,1,t.maker,t.article,t.designation,t.note) }
            val operationIds=mutableMapOf<String,Long>()
            assignments.forEach { item ->
                val pid=partIds[item.partCode] ?: return@forEach
                val opKey=item.partCode+"::"+item.operation
                val oid=operationIds.getOrPut(opKey) { db.addOperationAndGetId(pid,item.operation) }
                val tid=toolIds.getOrPut(item.tool.key()) { db.saveTool(null,item.tool.name,1,item.tool.maker,item.tool.article,item.tool.designation,item.tool.note) }
                db.attachToolToOperation(oid,tid,item.tool.durability)
            }
            toast("Импорт завершён: деталей ${importedParts.size}, карточек инструментов ${tools.size}")
            home()
        } catch(e:Exception) { toast("Ошибка импорта: ${e.message}") }
    }
    private fun backupDatabase() {
        val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/octet-stream"; putExtra(Intent.EXTRA_TITLE,"instrument_calc_backup.db") }
        startActivityForResult(i,backupCode)
    }
    private fun restoreDatabase() {
        AlertDialog.Builder(this).setTitle("Восстановить базу")
            .setMessage("Текущая база будет заменена содержимым резервной копии.")
            .setNegativeButton("Отмена",null).setPositiveButton("Выбрать копию") { _,_ ->
                val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/octet-stream" }
                startActivityForResult(i,restoreCode)
            }.show()
    }
    private fun restoreFromUri(uri:Uri) {
        val temp=java.io.File(cacheDir,"restore_check.db")
        try {
            contentResolver.openInputStream(uri)?.use { input -> temp.outputStream().use { input.copyTo(it) } } ?: throw IllegalStateException("Файл не прочитан")
            val check=android.database.sqlite.SQLiteDatabase.openDatabase(temp.absolutePath,null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
            check.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='parts'",null).use { if(!it.moveToFirst()) throw IllegalArgumentException("Это не резервная копия приложения") }
            check.close()
            db.close()
            val target=getDatabasePath("instrument_calc.db")
            java.io.File(target.absolutePath+"-wal").delete()
            java.io.File(target.absolutePath+"-shm").delete()
            temp.copyTo(target,true); temp.delete()
            db=AppDb(this); db.writableDatabase
            toast("Резервная копия восстановлена"); home()
        } catch(e:Exception) {
            temp.delete()
            db=AppDb(this)
            toast("Ошибка восстановления: ${e.message}")
        }
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK) return
        val uri=data?.data ?: return
        when(requestCode) {
            createExcelCode -> pendingExport?.invoke(uri)
            importExcelCode -> importWorkbook(uri)
            importToolsCode -> importToolCatalogWorkbook(uri)
            importPartsCode -> importPartsWorkbook(uri)
            importOperationsCode -> importOperationsWorkbook(uri,importOperationsPartId)
            backupCode -> try {
                db.close()
                contentResolver.openOutputStream(uri)?.use { out -> getDatabasePath("instrument_calc.db").inputStream().use { it.copyTo(out) } }
                db=AppDb(this); db.writableDatabase
                toast("Резервная копия сохранена")
            } catch(e:Exception) { db=AppDb(this); toast("Ошибка копирования базы: ${e.message}") }
            restoreCode -> restoreFromUri(uri)
        }
    }
}