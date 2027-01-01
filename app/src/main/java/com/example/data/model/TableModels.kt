package com.example.data.model

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class AppLanguage {
    FR,
    AR
}

enum class ColumnType {
    TEXT,
    NUMBER,
    CURRENCY,
    DATE,
    FORMULA
}

enum class PaperOrientation {
    AUTO,
    PORTRAIT,
    LANDSCAPE
}

@JsonClass(generateAdapter = true)
data class TableColumn(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val type: ColumnType = ColumnType.TEXT,
    val formula: String = "", // e.g., "A*B" or "B*C"
    val showTotal: Boolean = false
)

@JsonClass(generateAdapter = true)
data class TableRow(
    val id: String = UUID.randomUUID().toString(),
    val cells: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class CustomTable(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val subtitle: String = "", // Optional header note (e.g. client name, phone, date, ICE)
    val notes: String = "",    // Optional free-text notepad below the table
    val columns: List<TableColumn> = emptyList(),
    val rows: List<TableRow> = emptyList(),
    val currencySymbol: String = "DH",
    val language: AppLanguage = AppLanguage.FR,
    val primaryColorHex: String = "#0F2544",
    val accentColorHex: String = "#B8863B",
    val showRowNumbers: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class AppPrefs(
    val uiLanguage: AppLanguage = AppLanguage.FR,
    val defaultCurrency: String = "DH",
    val defaultPrimaryColorHex: String = "#0F2544"
)

@JsonClass(generateAdapter = true)
data class TableBackupPayload(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val prefs: AppPrefs = AppPrefs(),
    val tables: List<CustomTable> = emptyList()
)

enum class TablePresetKind {
    INVOICE_FR,
    INVOICE_AR,
    EXPENSES,
    PRODUCTS,
    CLIENTS,
    BLANK
}

object TablePresets {
    fun create(kind: TablePresetKind, defaultCurrency: String = "DH", defaultLang: AppLanguage = AppLanguage.FR): CustomTable {
        val now = System.currentTimeMillis()
        return when (kind) {
            TablePresetKind.INVOICE_FR -> {
                val cName = TableColumn(name = "Désignation", type = ColumnType.TEXT)
                val cQty = TableColumn(name = "Qté", type = ColumnType.NUMBER, showTotal = true)
                val cPrice = TableColumn(name = "Prix (DH)", type = ColumnType.CURRENCY)
                val cTotal = TableColumn(name = "Total", type = ColumnType.FORMULA, formula = "B*C", showTotal = true)
                CustomTable(
                    title = "Facture",
                    subtitle = "",
                    columns = listOf(cName, cQty, cPrice, cTotal),
                    rows = listOf(
                        TableRow(cells = mapOf(cQty.id to "1")),
                        TableRow(cells = mapOf(cQty.id to "1"))
                    ),
                    currencySymbol = defaultCurrency,
                    language = AppLanguage.FR,
                    createdAt = now,
                    updatedAt = now
                )
            }
            TablePresetKind.INVOICE_AR -> {
                val cName = TableColumn(name = "السلعة / الخدمة", type = ColumnType.TEXT)
                val cQty = TableColumn(name = "الكمية", type = ColumnType.NUMBER, showTotal = true)
                val cPrice = TableColumn(name = "الثمن", type = ColumnType.CURRENCY)
                val cTotal = TableColumn(name = "المجموع", type = ColumnType.FORMULA, formula = "B*C", showTotal = true)
                CustomTable(
                    title = "فاتورة",
                    subtitle = "",
                    columns = listOf(cName, cQty, cPrice, cTotal),
                    rows = listOf(
                        TableRow(cells = mapOf(cQty.id to "1")),
                        TableRow(cells = mapOf(cQty.id to "1"))
                    ),
                    currencySymbol = defaultCurrency,
                    language = AppLanguage.AR,
                    createdAt = now,
                    updatedAt = now
                )
            }
            TablePresetKind.EXPENSES -> {
                val cDate = TableColumn(name = if (defaultLang == AppLanguage.AR) "التاريخ" else "Date", type = ColumnType.DATE)
                val cLabel = TableColumn(name = if (defaultLang == AppLanguage.AR) "البيان" else "Libellé", type = ColumnType.TEXT)
                val cAmount = TableColumn(name = if (defaultLang == AppLanguage.AR) "المبلغ" else "Montant", type = ColumnType.CURRENCY, showTotal = true)
                CustomTable(
                    title = if (defaultLang == AppLanguage.AR) "المصاريف" else "Dépenses",
                    columns = listOf(cDate, cLabel, cAmount),
                    rows = listOf(TableRow(), TableRow()),
                    currencySymbol = defaultCurrency,
                    language = defaultLang,
                    createdAt = now,
                    updatedAt = now
                )
            }
            TablePresetKind.PRODUCTS -> {
                val cProd = TableColumn(name = if (defaultLang == AppLanguage.AR) "المنتج" else "Produit", type = ColumnType.TEXT)
                val cQty = TableColumn(name = if (defaultLang == AppLanguage.AR) "الكمية" else "Stock", type = ColumnType.NUMBER, showTotal = true)
                val cPrice = TableColumn(name = if (defaultLang == AppLanguage.AR) "الثمن" else "Prix", type = ColumnType.CURRENCY)
                val cVal = TableColumn(name = if (defaultLang == AppLanguage.AR) "القيمة" else "Valeur", type = ColumnType.FORMULA, formula = "B*C", showTotal = true)
                CustomTable(
                    title = if (defaultLang == AppLanguage.AR) "قائمة السلع" else "Produits",
                    columns = listOf(cProd, cQty, cPrice, cVal),
                    rows = listOf(TableRow()),
                    currencySymbol = defaultCurrency,
                    language = defaultLang,
                    createdAt = now,
                    updatedAt = now
                )
            }
            TablePresetKind.CLIENTS -> {
                val cName = TableColumn(name = if (defaultLang == AppLanguage.AR) "الاسم" else "Nom", type = ColumnType.TEXT)
                val cPhone = TableColumn(name = if (defaultLang == AppLanguage.AR) "الهاتف" else "Téléphone", type = ColumnType.TEXT)
                val cCity = TableColumn(name = if (defaultLang == AppLanguage.AR) "المدينة" else "Ville", type = ColumnType.TEXT)
                val cBal = TableColumn(name = if (defaultLang == AppLanguage.AR) "المتبقي" else "Solde", type = ColumnType.CURRENCY, showTotal = true)
                CustomTable(
                    title = if (defaultLang == AppLanguage.AR) "الزبناء" else "Clients",
                    columns = listOf(cName, cPhone, cCity, cBal),
                    rows = listOf(TableRow()),
                    currencySymbol = defaultCurrency,
                    language = defaultLang,
                    createdAt = now,
                    updatedAt = now
                )
            }
            TablePresetKind.BLANK -> {
                val c1 = TableColumn(name = if (defaultLang == AppLanguage.AR) "العمود 1" else "Colonne 1", type = ColumnType.TEXT)
                val c2 = TableColumn(name = if (defaultLang == AppLanguage.AR) "العمود 2" else "Colonne 2", type = ColumnType.TEXT)
                CustomTable(
                    title = if (defaultLang == AppLanguage.AR) "جدول جديد" else "Nouveau tableau",
                    columns = listOf(c1, c2),
                    rows = listOf(TableRow()),
                    currencySymbol = defaultCurrency,
                    language = defaultLang,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
    }
}
