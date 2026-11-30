import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import io.ktor.server.html.*
import io.ktor.http.*
import kotlinx.html.*
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// Данные одного товара из исходной таблицы Products_import.xlsx
data class ProductData(
    val category: String,
    val subcategory: String,
    val image: String,
    val name: String,
    val manufacturer: String,
    val description: String,
    val composition: String,
    val price: Int,
    val stock: Int
)

data class SizeAvailability(
    val size: String,
    val quantity: Int
)

data class CartItem(val productId: Int, val size: String, var quantity: Int)

private val carts = ConcurrentHashMap<String, MutableList<CartItem>>()

data class Product(
    val id: Int,
    val category: String,
    val subcategory: String,
    val image: String,
    val name: String,
    val manufacturer: String,
    val description: String,
    val composition: String,
    val price: Int,
    val stock: Int,
    val sizes: List<SizeAvailability>
)

// Все 31 товар перенесены из Products_import.xlsx.
private val catalog = listOf(
        ProductData("Детская обувь", "Кроссовки", "IMG_KS_195217.png", "Кроссовки детские «Звёздочка» экокожа", "Малыш-Спорт", "Кроссовки детские «Звёздочка» экокожа. Производитель: ООО «Малыш-Спорт», г. Смоленск", "Верх — экокожа (полиуретан на хлопковой основе), подкладка — хлопок 100%, подошва — ПВХ", 2190, 120),
        ProductData("Детская обувь", "Кроссовки", "IMG_KS_195213.png", "Кроссовки детские «Гонщик» экокожа", "Топ-Топ", "Кроссовки детские «Гонщик» экокожа. Производитель: Фабрика «Топ-Топ», г. Киров", "Верх — экокожа (микрофибра), подкладка — текстиль сетчатый (полиэстер), подошва — термопластичная резина (ТЭП)", 2490, 4),
        ProductData("Детская обувь", "Кроссовки", "IMG_KS_195222.png", "Кроссовки детские «Радуга» экокожа перфорированная", "Лапушка", "Кроссовки детские «Радуга» экокожа перфорированная. Производитель: ИП Смирнова Л.В. (бренд «Лапушка»), г. Вологда", "Верх — экокожа перфорированная, вставки — нейлон, стелька — ортопедическая с латексной подушкой, подошва — ЭВА", 1990, 60),
        ProductData("Детская обувь", "Сапоги", "IMG_KB_185501.png", "Сапожки детские «Снежинка» зимние на меху", "Тёплые ножки", "Сапожки детские «Снежинка» зимние на меху. Производитель: ООО «Тёплые ножки», г. Новосибирск", "Верх — экокожа морозостойкая, утеплитель — искусственный мех (акрил 70%, полиэстер 30%), подкладка — флис, подошва — термоэластопласт (ТЭП)", 3490, 30),
        ProductData("Детская обувь", "Сапоги", "IMG_KB_164816.png", "Сапожки детские «Медвежонок» демисезонные непромокаемые", "Северята", "Сапожки детские «Медвежонок» демисезонные непромокаемые. Производитель: Компания «Северята», г. Архангельск", "Верх — плащёвая ткань с водоотталкивающей пропиткой (полиэстер 100%), отделка — экокожа, подкладка — микрофибра, мембрана — AirTex, подошва — резина", 3190, 15),
        ProductData("Детская обувь", "Сапоги", "IMG_KB_164811.png", "Сапожки детские «Принцесса» кожаные", "Весна", "Сапожки детские «Принцесса» кожаные. Производитель: Мастерская «Весна», г. Тула", "Верх — натуральная кожа (КРС), подкладка — шерсть натуральная (70%), байка (30%), стелька — войлочная, подошва — полиуретан", 4290, 12),
        ProductData("Детская обувь", "Босоножки", "IMG_KSd_195207.png", "Сандалии детские «Пчёлка» ортопедические летние", "Здоровый шаг", "Сандалии детские «Пчёлка» ортопедические летние. Производитель: ООО «Здоровый шаг», г. Воронеж", "Верх — нубук натуральный, подкладка — кожа растительного дубления, стелька — анатомическая с супинатором (латекс + пробка), подошва — каучук", 2790, 16),
        ProductData("Детская обувь", "Босоножки", "IMG_KSd_185508.png", "Сандалии детские «Морячок» текстильные с фиксатором", "Карапуз", "Сандалии детские «Морячок» текстильные с фиксатором. Производитель: ИП Кузнецов А.Д. (бренд «Карапуз»), г. Краснодар", "Верх — джинсовая ткань (хлопок 100%), окантовка — искусственная кожа, подкладка — хлопок, подошва — ЭВА лёгкая", 1690, 28),
        ProductData("Детская обувь", "Туфли", "IMG_KSho_185512.png", "Туфли детские «Бантик» лаковые праздничные", "Маленький франт", "Туфли детские «Бантик» лаковые праздничные. Производитель: Дом обуви «Маленький франт», г. Москва", "Верх — искусственная лаковая кожа (ПВХ), носок усиленный — термопластичный полиуретан, подкладка — кожа искусственная дышащая, стелька — анатомическая с амортизацией, подошва — полиуретан", 2390, 21),
        ProductData("Женская обувь", "Сапоги", "IMG_WB_170905.png", "Сапоги зимние натуральная кожа", "Барбари", "Сапоги женские зимние, нескользящая, устойчивая подошва, натуральный мех. Производитель: Дом обуви «Барбари», г. Новороссийск ", "Верх — натуральная кожа, подкладка — евромех, натуральный мех, текстильный утеплитель, подошва — резина", 25000, 24),
        ProductData("Женская обувь", "Сапоги", "IMG_WB_170859.png", "Сапоги осенние натуральная кожа", "Барбари", "Сапоги женские демисезонные из высококачественной натуральной кожи. Производитель: Дом обуви «Барбари», г. Новороссийск ", "Верх — натуральная кожа, подкладка — текстильный утеплитель, стелька — текстиль, подошва — ТПР", 15000, 4),
        ProductData("Женская обувь", "Сапоги", "IMG_WB_170906.png", "Сапоги трубы демисезонные замшевые", "Твой комфорт", "Сапоги женские демисезонные замшевые. Производитель: ОАО «Твой комфорт», г. Ярославль", "Верх — натуральная замша, утепленные, тракторная подошва, стелька — байка, подошва — резина", 17000, 15),
        ProductData("Женская обувь", "Босоножки", "IMG_WSd_174332.png", "Босоножки «Песчаный берег» коричневые", "Стиль и комфорт", "Коричневая кожаная модель с открытым носком, боковой пряжкой и закрытым каблуком. Производитель: ИП «Стиль и комфорт», г. Санкт-Петербург", "Верх — 100% козья кожа, подкладка — 100% кожа; подошва: 100% кожа", 7500, 50),
        ProductData("Женская обувь", "Босоножки", "IMG_WSd_185156.png", "Женские босоножки «Черный кофе» со скульптурным каблуком", "Кожевенные традиции", "Открытый носок и ремешок со сборной пряжкой, низкий каблук и резиновая подошва гарантируют комфорт. Производитель: ЗАО «Кожевенные традиции», г. Вятка", "Верх — кожа собственного производств, подкладка — кожа; подошва: резина", 5600, 3),
        ProductData("Женская обувь", "Босоножки", "IMG_WSd_185551.png", "Босоножки женские «Летний бриз»", "Модный силуэт", "Босоножки женские кожаные белые, регулируемый ремешок, закрытый каблук и кожаная подошва. Производитель: ООО «Модный силуэт», г. Кострома", "Верх — натуральная кожа, подкладка — натуральная кожа, подошва — кожа", 7130, 69),
        ProductData("Женская обувь", "Туфли", "IMG_WSho_174409.png", "Демисезонные туфли натуральная кожа", "Модный силуэт", "Комфортные лаконичные лодочки, классический дизайна с современными акцентами. Производитель: ООО «Модный силуэт», г. Кострома", "Верх — натуральная овечья кожа, подкладка и стелька — натуральная овечья кожа, подошва — резина", 12340, 75),
        ProductData("Женская обувь", "Туфли", "IMG_WSho_185202.png", "Туфли женские натуральная кожа с металлическими вставками", "Кожевенные традиции", "Стильные туфли для весеннего и летнего сезона. Производитель: ЗАО «Кожевенные традиции», г. Вятка", "Верх — натуральная телячьей кожа, металлическая пряжка, подкладка и стелька— натуральная овечья кожа, подошва — резина", 7757, 16),
        ProductData("Женская обувь", "Туфли", "IMG_WSho_185545.png", "Туфли классические лодочки натуральная кожа", "Стиль и комфорт", "Модель из натуральной кожи, классический острый носок и изящная шпилька. Производитель: ИП «Стиль и комфорт», г. Санкт-Петербург", "Верх — натуральная кожа, подкладка и стелька — натуральная кожа, подошва — тунит", 7550, 18),
        ProductData("Женская обувь", "Кроссовки", "IMG_WS_174110.png", "Кроссовки белые с оранжевым и красным", "Топ-Топ", "Многослойный верх из кожи и текстиля. Производитель: Фабрика «Топ-Топ», г. Киров", "Верх — 70% кожа, 30% текстиль, подкладка — текстиль, подошва — резина", 9450, 4),
        ProductData("Женская обувь", "Кроссовки", "IMG_WS_185528.png", "Кроссовки летние кожаные", "Топ-Топ", "Уверенность на каждом шагу. Материал обеспечивает долговечность и комфорт при носке. Производитель: Фабрика «Топ-Топ», г. Киров", "Верх — 87% кожа, 11% текстиль, 2% синтетика; подкладка: 100% текстиль; подошва: резина, пластик", 8565, 20),
        ProductData("Женская обувь", "Кроссовки", "IMG_WS_185535.png", "Кроссовки кожаные", "Стиль и комфорт", "Кроссовки женские из натуральной кожи. Производитель: ИП «Стиль и комфорт», г. Санкт-Петербург", "Верх — натуральная кожа, подкладка — кожа, подошва — полиуретан", 8765, 64),
        ProductData("Женская обувь", "Кроссовки", "IMG_WS_185538.png", "Кроссовки «Стиль и комфорт»", "Стиль и комфорт", "Кроссовки женские из натуральной кожи и синтетических материалов, сетчатые вставки. Производитель: ИП «Стиль и комфорт», г. Санкт-Петербург", "Верх — 70% кожа, 20% полиамид, 10% полиуретан; подкладка — текстиль, подошва — ТПУ", 7795, 6),
        ProductData("Мужская обувь", "Кроссовки", "IMG_MS_185531.png", "Кроссовки для бега «Драйв»", "Азимут", "Сочетание стиля, комфорта и современных технологий. Производитель: Фабрика «Азимут», г. Санкт-Петербург", "Верх —  сетка, подкладка — текстиль, подошва —  резина", 6550, 72),
        ProductData("Мужская обувь", "Кроссовки", "IMG_MS_185532.png", "Кроссовки «Азимут Бег»", "Азимут", "Универсальный выбор для повседневного использования. Производитель: Фабрика «Азимут», г. Санкт-Петербург", "Верх — 6% кожа, 29% текстиль, 15% полимерные материалы; подкладка — 100% текстиль; подошва — полимерные материалы, резина", 7890, 300),
        ProductData("Мужская обувь", "Кроссовки", "IMG_MS_185533.png", "Кроссовки", "Топ-Топ", "Кроссовки для мужчин, идеальное сочетание стиля и комфорта. Производитель: Фабрика «Топ-Топ», г. Киров", "Верх — 56% кожа, 29% текстиль, 15% полимерные материалы; подкладка — 100% текстиль; подошва — полимерные материалы, резина", 9567, 9),
        ProductData("Мужская обувь", "Туфли", "IMG_MSho_190514.png", "Черные туфли в классическом стиле — база для деловых образов", "Барбари", "Модель выполнена из натуральной кожи, на резиновой подошве. Производитель: Дом обуви «Барбари», г. Новороссийск ", "Верх — натуральная кожа, подкладка — текстиль, стелька — натуральная кожа, подошва — резина", 24569, 69),
        ProductData("Мужская обувь", "Туфли", "IMG_MSho_190518.png", "Туфли мужские светлые классика демисезонные", "Берестов", "Туфли на низком каблуке кожаные", "Верх — натуральная кожа, подкладка — текстиль, стелька — натуральная кожа, подошва — ТЭП", 10155, 45),
        ProductData("Мужская обувь", "Туфли", "IMG_MSho_191612.png", "Туфли из натуральной кожи", "Берестов", "Модель выполнена из натуральной кожи, на резиновой подошве, поддеживает классический и деловой стиль образов. Производитель: Дом обуви «Берестов», г. Москва", "Верх — натуральная кожа, подкладка — натуральная кожа, стелька — натуральная кожа, подошва — резина", 25625, 3),
        ProductData("Мужская обувь", "Ботинки", "IMG_MB_174349.png", "Ботинки мужские демисезонные", "Барбари", "Ботинки из натуральной кожи темно-коричневого и черного цвета на шнурках. Производитель: Дом обуви «Берестов», г. Москва", "Верх — натуральная кожа, подкладка — текстиль, подошва — искусственный материал", 21500, 2),
        ProductData("Мужская обувь", "Ботинки", "IMG_MB_191200.png", "Ботинки черные из натуральной кожи", "Кожевенные традиции", "Ботинки представляют баланс традиций и современности. Выполнены из натуральной кожи насыщенного черного цвета. Производитель: ЗАО «Кожевенные традиции», г. Вятка", "Верх — натуральная кожа, подкладка — ворсин, стелька — ворсин, подошва — тунит", 14567, 40),
        ProductData("Мужская обувь", "Ботинки", "IMG_MB_191205.png", "Ботинки зимние классические", "Барбари", "Выбор на каждый день — натуральная кожа, натуральный мех. Производитель: Дом обуви «Барбари», г. Новороссийск ", "Верх — натуральная кожа, подкладка — натуральный мех, стелька — натуральный мех, подошва — ТЭП", 15670, 60)
)

// Наличие по размерам из Stock_Items_import.xlsx (92 строки исходной таблицы).
private val sizeStock = listOf(
    Triple(1, "20", 20),
    Triple(1, "21", 20),
    Triple(1, "22", 20),
    Triple(1, "23", 20),
    Triple(1, "24", 20),
    Triple(1, "25", 20),
    Triple(2, "33", 2),
    Triple(2, "34", 2),
    Triple(3, "19", 30),
    Triple(3, "20", 30),
    Triple(4, "19", 15),
    Triple(4, "20", 15),
    Triple(5, "21", 5),
    Triple(5, "22", 5),
    Triple(5, "23", 5),
    Triple(6, "18", 4),
    Triple(6, "19", 4),
    Triple(6, "20", 4),
    Triple(7, "21", 4),
    Triple(7, "22", 4),
    Triple(7, "23", 4),
    Triple(7, "24", 4),
    Triple(8, "27", 7),
    Triple(8, "28", 7),
    Triple(8, "29", 7),
    Triple(8, "30", 7),
    Triple(9, "18", 7),
    Triple(9, "19", 7),
    Triple(9, "20", 7),
    Triple(10, "36", 12),
    Triple(10, "37", 12),
    Triple(11, "39", 2),
    Triple(11, "40", 2),
    Triple(12, "37", 5),
    Triple(12, "39", 5),
    Triple(12, "40", 5),
    Triple(13, "36", 10),
    Triple(13, "37", 10),
    Triple(13, "38", 10),
    Triple(13, "39", 10),
    Triple(13, "40", 10),
    Triple(14, "35", 3),
    Triple(15, "37", 23),
    Triple(15, "39", 23),
    Triple(15, "40", 23),
    Triple(16, "36", 25),
    Triple(16, "37", 25),
    Triple(16, "38", 25),
    Triple(17, "36", 4),
    Triple(17, "38", 4),
    Triple(17, "39", 4),
    Triple(17, "40", 4),
    Triple(18, "35", 9),
    Triple(18, "38", 9),
    Triple(19, "35", 2),
    Triple(19, "36", 2),
    Triple(20, "37", 5),
    Triple(20, "37.5", 5),
    Triple(20, "38", 5),
    Triple(20, "38.5", 5),
    Triple(21, "35", 16),
    Triple(21, "36", 16),
    Triple(21, "38", 16),
    Triple(21, "39", 16),
    Triple(22, "35", 3),
    Triple(22, "38", 3),
    Triple(23, "41.5", 18),
    Triple(23, "42", 18),
    Triple(23, "42.5", 18),
    Triple(23, "43", 18),
    Triple(24, "38", 50),
    Triple(24, "38.5", 50),
    Triple(24, "39", 50),
    Triple(24, "39.5", 50),
    Triple(24, "40", 50),
    Triple(24, "41", 50),
    Triple(25, "41", 3),
    Triple(25, "42", 3),
    Triple(25, "44", 3),
    Triple(26, "40", 23),
    Triple(26, "41", 23),
    Triple(26, "43", 23),
    Triple(27, "42", 15),
    Triple(27, "43", 15),
    Triple(27, "44", 15),
    Triple(28, "44", 3),
    Triple(29, "41", 1),
    Triple(29, "42", 1),
    Triple(30, "42", 20),
    Triple(30, "43", 20),
    Triple(31, "41", 30),
    Triple(31, "42", 30)
)


fun main() {
    println("=== ЧУДО ОБУВЬ: ЗАПУСК ===")
    val connection = DriverManager.getConnection("jdbc:sqlite:shop.db")
    createDatabase(connection)

    embeddedServer(Netty, port = 8080) {
        routing {
            get("/") {
                val allProducts = getProducts(connection)
                val query = call.request.queryParameters["q"]?.trim().orEmpty()
                val selectedCategory = call.request.queryParameters["category"].orEmpty()
                val selectedManufacturer = call.request.queryParameters["manufacturer"].orEmpty()
                val selectedSize = call.request.queryParameters["size"]?.trim().orEmpty()
                val sort = call.request.queryParameters["sort"].orEmpty()

                val categories = allProducts.map { it.category }.distinct().sorted()
                val manufacturers = allProducts.map { it.manufacturer }.distinct().sorted()

                var products = allProducts.filter { product ->
                    (query.isBlank() ||
                        product.name.contains(query, ignoreCase = true) ||
                        product.description.contains(query, ignoreCase = true)) &&
                    (selectedCategory.isBlank() || product.category == selectedCategory) &&
                    (selectedManufacturer.isBlank() || product.manufacturer == selectedManufacturer) &&
                    (selectedSize.isBlank() || product.sizes.any {
                        it.size.equals(selectedSize, ignoreCase = true) && it.quantity > 0
                    })
                }

                products = when (sort) {
                    "price_asc" -> products.sortedBy { it.price }
                    "price_desc" -> products.sortedByDescending { it.price }
                    else -> products
                }

                call.respondHtml {
                    head {
                        title { +"Чудо Обувь — каталог" }
                        meta { charset = "UTF-8" }
                        meta {
                            name = "viewport"
                            content = "width=device-width, initial-scale=1.0"
                        }
                        style {
                            unsafe {
                                +"""
                                * { box-sizing: border-box; }
                                body { margin:0; font-family:Calibri,Arial,sans-serif; background:#f7fbfa; color:#333; }
                                header { background:#D2F6E7; padding:25px 18px; text-align:center; }
                                header h1 { margin:0; color:#397f7c; font-size:36px; }
                                header p { margin:8px 0 0; font-size:18px; }
                                nav { background:#70B2AF; padding:14px; text-align:center; }
                                nav a { color:white; text-decoration:none; margin:0 16px; font-size:18px; font-weight:bold; }
                                main { max-width:1400px; margin:28px auto; padding:0 20px; }
                                h2 { color:#397f7c; text-align:center; font-size:29px; }
                                .count { text-align:center; color:#557; margin-bottom:22px; }
                                .products { display:grid; grid-template-columns:repeat(auto-fit,minmax(240px,1fr)); gap:22px; }
                                .product { background:white; border-radius:12px; padding:16px; box-shadow:0 3px 12px rgba(0,0,0,.08); }
                                .product.low { background:#FF8080; }
                                .product img { width:100%; height:210px; object-fit:contain; background:#f0f7f5; border-radius:8px; }
                                .no-image { height:210px; display:flex; align-items:center; justify-content:center; background:#f0f7f5; border-radius:8px; font-size:60px; }
                                .product h3 { color:#397f7c; font-size:18px; min-height:44px; }
                                .meta { font-size:14px; color:#555; }
                                .price { color:#397f7c; font-size:22px; font-weight:bold; }
                                .stock { font-weight:bold; }
                                .filters { background:white; padding:18px; margin:22px 0; border-radius:12px; display:flex; flex-wrap:wrap; gap:12px; align-items:end; box-shadow:0 3px 12px rgba(0,0,0,.06); }
                                .filters label { display:flex; flex-direction:column; gap:6px; font-weight:bold; color:#397f7c; }
                                .filters input, .filters select { min-width:150px; padding:10px; border:1px solid #b8d8d2; border-radius:7px; font:inherit; }
                                .filters button { padding:11px 18px; border:0; border-radius:7px; background:#70B2AF; color:white; font-weight:bold; cursor:pointer; }
                                .filters a { color:#397f7c; padding:10px; }
                                footer { margin-top:40px; padding:24px; text-align:center; background:#D2F6E7; }
                                @media(max-width:600px) { header h1 {font-size:29px;} nav a {margin:0 8px;} }
                                """.trimIndent()
                            }
                        }
                    }
                    body {
                        header {
                            h1 { +"Чудо Обувь" }
                            p { +"Магазин качественной и удобной обуви" }
                        }
                        nav {
                            a(href = "/") { +"Главная" }
                            a(href = "/#catalog") { +"Каталог" }
                            a(href = "/cart") { +"Корзина" }
                        }
                        main {
                            h2 { +"Каталог обуви" }
                            p(classes = "count") { +"Найдено товаров: ${products.size} из ${allProducts.size}" }

                            form(action = "/", method = FormMethod.get, classes = "filters") {
                                label {
                                    +"Поиск по названию"
                                    input(type = InputType.text, name = "q") {
                                        value = query
                                        placeholder = "Например, кроссовки"
                                    }
                                }
                                label {
                                    +"Категория"
                                    select {
                                        name = "category"
                                        option {
                                            value = ""
                                            selected = selectedCategory.isBlank()
                                            +"Все категории"
                                        }
                                        for (categoryName in categories) {
                                            option {
                                                value = categoryName
                                                selected = selectedCategory == categoryName
                                                +categoryName
                                            }
                                        }
                                    }
                                }
                                label {
                                    +"Производитель"
                                    select {
                                        name = "manufacturer"
                                        option {
                                            value = ""
                                            selected = selectedManufacturer.isBlank()
                                            +"Все производители"
                                        }
                                        for (manufacturerName in manufacturers) {
                                            option {
                                                value = manufacturerName
                                                selected = selectedManufacturer == manufacturerName
                                                +manufacturerName
                                            }
                                        }
                                    }
                                }
                                label {
                                    +"Размер"
                                    input(type = InputType.text, name = "size") {
                                        value = selectedSize
                                        placeholder = "Например, 38"
                                    }
                                }
                                label {
                                    +"Сортировка"
                                    select {
                                        name = "sort"
                                        option {
                                            value = ""
                                            selected = sort.isBlank()
                                            +"По умолчанию"
                                        }
                                        option {
                                            value = "price_asc"
                                            selected = sort == "price_asc"
                                            +"Сначала дешевле"
                                        }
                                        option {
                                            value = "price_desc"
                                            selected = sort == "price_desc"
                                            +"Сначала дороже"
                                        }
                                    }
                                }
                                button(type = ButtonType.submit) { +"Применить" }
                                a(href = "/") { +"Сбросить" }
                            }

                            if (products.isEmpty()) {
                                p(classes = "count") { +"По вашему запросу ничего не найдено. Измените параметры поиска." }
                            }
                            div(classes = "products") {
                                for (product in products) {
                                    div(classes = if (product.stock <= 3) "product low" else "product") {
                                        if (product.image.isNotBlank()) {
                                            img {
                                                src = "/images/${product.image}"
                                                alt = product.name
                                            }
                                        } else {
                                            div(classes = "no-image") { +"👟" }
                                        }
                                        h3 { +product.name }
                                        p(classes = "meta") { +"Категория: ${product.category} / ${product.subcategory}" }
                                        p(classes = "meta") { +"Производитель: ${product.manufacturer}" }
                                        p(classes = "price") { +"${product.price} руб." }
                                        p(classes = "stock") {
                                            if (product.stock <= 3) {
                                                +"Осталось: ${product.stock} пар — мало на складе!"
                                            } else {
                                                +"В наличии: ${product.stock} пар"
                                            }
                                        }
                                        details {
                                            summary { +"Размеры и наличие" }
                                            ul {
                                                for (sizeInfo in product.sizes) {
                                                    li {
                                                        +"Размер ${sizeInfo.size}: ${sizeInfo.quantity} пар"
                                                    }
                                                }
                                            }
                                        }
                                        p(classes = "meta") { +product.description }
                                        details {
                                            summary { +"Состав" }
                                            p(classes = "meta") { +product.composition }
                                        }
                                        if (product.sizes.any { it.quantity > 0 }) {
                                            form(action = "/cart/add", method = FormMethod.post) {
                                                input(type = InputType.hidden, name = "productId") {
                                                    value = product.id.toString()
                                                }
                                                label {
                                                    +"Выберите размер"
                                                    select {
                                                        name = "size"
                                                        for (sizeInfo in product.sizes.filter { it.quantity > 0 }) {
                                                            option {
                                                                value = sizeInfo.size
                                                                +"${sizeInfo.size} (есть ${sizeInfo.quantity})"
                                                            }
                                                        }
                                                    }
                                                }
                                                label {
                                                    +"Количество"
                                                    input(type = InputType.number, name = "quantity") {
                                                        value = "1"
                                                        min = "1"
                                                        max = product.stock.toString()
                                                    }
                                                }
                                                button(type = ButtonType.submit) { +"Добавить в корзину" }
                                            }
                                        } else {
                                            p(classes = "meta") { +"Нет размеров в наличии для заказа" }
                                        }
                                    }
                                }
                            }
                        }
                        footer {
                            p { +"© Чудо Обувь" }
                            p { +"Качественная обувь для всей семьи" }
                        }
                    }
                }
            }

            post("/cart/add") {
                val params = call.receiveParameters()
                val productId = params["productId"]?.toIntOrNull()
                val size = params["size"]?.trim().orEmpty()
                val quantity = params["quantity"]?.toIntOrNull() ?: 1
                val product = productId?.let { id -> getProducts(connection).firstOrNull { it.id == id } }
                val available = product?.sizes?.firstOrNull { it.size == size }?.quantity ?: 0

                if (product == null || quantity < 1 || available < 1) {
                    call.respondRedirect("/")
                    return@post
                }

                val cartId = call.request.cookies["cartId"]
                    ?: UUID.randomUUID().toString().also {
                        call.response.cookies.append(Cookie("cartId", it, httpOnly = true, path = "/"))
                    }
                val cart = carts.computeIfAbsent(cartId) { mutableListOf() }
                synchronized(cart) {
                    val existing = cart.firstOrNull { it.productId == productId && it.size == size }
                    val alreadyAdded = existing?.quantity ?: 0
                    if (alreadyAdded + quantity <= available) {
                        if (existing != null) existing.quantity += quantity
                        else cart.add(CartItem(productId!!, size, quantity))
                    }
                }
                call.respondRedirect("/cart")
            }

            post("/cart/remove") {
                val params = call.receiveParameters()
                val productId = params["productId"]?.toIntOrNull()
                val size = params["size"]?.trim().orEmpty()
                val cartId = call.request.cookies["cartId"]
                if (cartId != null && productId != null) {
                    val cart = carts[cartId]
                    if (cart != null) synchronized(cart) {
                        cart.removeAll { it.productId == productId && it.size == size }
                    }
                }
                call.respondRedirect("/cart")
            }

            get("/cart") {
                val cartId = call.request.cookies["cartId"]
                val cart = cartId?.let { carts[it] }
                val cartItems = if (cart == null) emptyList() else synchronized(cart) { cart.toList() }
                val productsById = getProducts(connection).associateBy { it.id }
                var total = 0

                call.respondHtml {
                    head {
                        title { +"Чудо Обувь — корзина" }
                        meta { charset = "UTF-8" }
                        meta {
                            name = "viewport"
                            content = "width=device-width, initial-scale=1.0"
                        }
                        style {
                            unsafe {
                                +"""
                                * { box-sizing: border-box; }
                                body { margin:0; font-family:Calibri,Arial,sans-serif; background:#f7fbfa; color:#333; }
                                header { background:#D2F6E7; padding:25px 18px; text-align:center; }
                                header h1 { margin:0; color:#397f7c; font-size:36px; }
                                nav { background:#70B2AF; padding:14px; text-align:center; }
                                nav a { color:white; text-decoration:none; margin:0 16px; font-size:18px; font-weight:bold; }
                                main { max-width:1000px; margin:28px auto; padding:0 20px; }
                                h2 { color:#397f7c; text-align:center; }
                                .cart-item { background:white; padding:18px; margin:14px 0; border-radius:12px; box-shadow:0 3px 12px rgba(0,0,0,.07); }
                                .price { color:#397f7c; font-weight:bold; font-size:20px; }
                                button { padding:10px 16px; border:0; border-radius:7px; background:#70B2AF; color:white; font-weight:bold; cursor:pointer; }
                                .remove { background:#b85b5b; }
                                .total { text-align:right; color:#397f7c; font-size:24px; font-weight:bold; margin-top:24px; }
                                footer { margin-top:40px; padding:24px; text-align:center; background:#D2F6E7; }
                                """.trimIndent()
                            }
                        }
                    }
                    body {
                        header {
                            h1 { +"Чудо Обувь" }
                            p { +"Ваша корзина покупок" }
                        }
                        nav {
                            a(href = "/") { +"Главная" }
                            a(href = "/#catalog") { +"Каталог" }
                            a(href = "/cart") { +"Корзина" }
                        }
                        main {
                            h2 { +"Корзина" }
                            if (cartItems.isEmpty()) {
                                p { +"Корзина пока пуста." }
                                p { a(href = "/") { +"Перейти в каталог" } }
                            } else {
                                for (item in cartItems) {
                                    val product = productsById[item.productId]
                                    if (product != null) {
                                        val lineTotal = product.price * item.quantity
                                        total += lineTotal
                                        div(classes = "cart-item") {
                                            h3 { +product.name }
                                            p { +"Размер: ${item.size}" }
                                            p { +"Количество: ${item.quantity}" }
                                            p(classes = "price") { +"Цена: ${product.price} руб. за пару" }
                                            p(classes = "price") { +"Сумма: $lineTotal руб." }
                                            form(action = "/cart/remove", method = FormMethod.post) {
                                                input(type = InputType.hidden, name = "productId") {
                                                    value = item.productId.toString()
                                                }
                                                input(type = InputType.hidden, name = "size") {
                                                    value = item.size
                                                }
                                                button(type = ButtonType.submit, classes = "remove") { +"Удалить" }
                                            }
                                        }
                                    }
                                }
                                p(classes = "total") { +"Итого: $total руб." }
                                p { a(href = "/") { +"Продолжить покупки" } }
                            }
                        }
                        footer {
                            p { +"© Чудо Обувь" }
                            p { +"Качественная обувь для всей семьи" }
                        }
                    }
                }
            }

            get("/images/{filename}") {
                val filename = call.parameters["filename"]
                if (filename == null || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
                    call.respond(HttpStatusCode.BadRequest)
                    return@get
                }
                // В проекте папка называется Images с заглавной буквы.
                val imageFile = File("src/main/resources/Images", filename)
                if (imageFile.exists() && imageFile.isFile) {
                    call.respondFile(imageFile)
                } else {
                    call.respond(HttpStatusCode.NotFound, "Не найдена фотография: $filename")
                }
            }
        }
    }.start(wait = true)
}

fun createDatabase(connection: Connection) {
    connection.createStatement().executeUpdate(
        """
        CREATE TABLE IF NOT EXISTS Products (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            category TEXT DEFAULT '',
            subcategory TEXT DEFAULT '',
            image TEXT DEFAULT '',
            name TEXT NOT NULL,
            manufacturer TEXT DEFAULT '',
            description TEXT DEFAULT '',
            composition TEXT DEFAULT '',
            price INTEGER NOT NULL,
            stock INTEGER DEFAULT 0
        )
        """.trimIndent()
    )

    val columns = connection.createStatement().executeQuery("PRAGMA table_info(Products)")
    val existing = mutableSetOf<String>()
    while (columns.next()) existing.add(columns.getString("name"))
    columns.close()

    val requiredColumns = listOf(
        "category" to "TEXT DEFAULT ''",
        "subcategory" to "TEXT DEFAULT ''",
        "image" to "TEXT DEFAULT ''",
        "manufacturer" to "TEXT DEFAULT ''",
        "description" to "TEXT DEFAULT ''",
        "composition" to "TEXT DEFAULT ''",
        "stock" to "INTEGER DEFAULT 0"
    )
    for ((name, type) in requiredColumns) {
        if (name !in existing) {
            connection.createStatement().executeUpdate(
                "ALTER TABLE Products ADD COLUMN $name $type"
            )
        }
    }

    connection.createStatement().executeUpdate(
        """
        CREATE TABLE IF NOT EXISTS ProductSizes (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            product_id INTEGER NOT NULL,
            size TEXT NOT NULL,
            quantity INTEGER NOT NULL DEFAULT 0,
            FOREIGN KEY(product_id) REFERENCES Products(id)
        )
        """.trimIndent()
    )

    connection.autoCommit = false
    try {
        connection.createStatement().executeUpdate("DELETE FROM ProductSizes")
        connection.createStatement().executeUpdate("DELETE FROM Products")

        val insertProduct = connection.prepareStatement(
            """
            INSERT INTO Products
            (category, subcategory, image, name, manufacturer, description, composition, price, stock)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        )

        for ((index, item) in catalog.withIndex()) {
            val actualTotal = sizeStock
                .filter { it.first == index + 1 }
                .sumOf { it.third }

            insertProduct.setString(1, item.category)
            insertProduct.setString(2, item.subcategory)
            insertProduct.setString(3, item.image)
            insertProduct.setString(4, item.name)
            insertProduct.setString(5, item.manufacturer)
            insertProduct.setString(6, item.description)
            insertProduct.setString(7, item.composition)
            insertProduct.setInt(8, item.price)
            insertProduct.setInt(9, actualTotal)
            insertProduct.executeUpdate()
        }
        insertProduct.close()

        val findProductId = connection.prepareStatement(
            "SELECT id FROM Products WHERE name = ? AND manufacturer = ? ORDER BY id DESC LIMIT 1"
        )
        val insertSize = connection.prepareStatement(
            "INSERT INTO ProductSizes (product_id, size, quantity) VALUES (?, ?, ?)"
        )

        for ((productIndex, size, quantity) in sizeStock) {
            val item = catalog[productIndex - 1]
            findProductId.setString(1, item.name)
            findProductId.setString(2, item.manufacturer)
            val result = findProductId.executeQuery()
            if (result.next()) {
                insertSize.setInt(1, result.getInt("id"))
                insertSize.setString(2, size)
                insertSize.setInt(3, quantity)
                insertSize.executeUpdate()
            }
            result.close()
        }

        findProductId.close()
        insertSize.close()
        connection.commit()
        println("=== ЗАГРУЖЕНО ${catalog.size} ТОВАРОВ И ${sizeStock.size} ПОЗИЦИЙ ПО РАЗМЕРАМ ===")
    } catch (error: Exception) {
        connection.rollback()
        throw error
    } finally {
        connection.autoCommit = true
    }
}

fun getProducts(connection: Connection): List<Product> {
    val products = mutableListOf<Product>()
    val result = connection.createStatement().executeQuery(
        """
        SELECT id, category, subcategory, image, name, manufacturer,
               description, composition, price, stock
        FROM Products
        ORDER BY id
        """.trimIndent()
    )

    val sizeQuery = connection.prepareStatement(
        "SELECT size, quantity FROM ProductSizes WHERE product_id = ? ORDER BY CAST(size AS REAL)"
    )

    while (result.next()) {
        val productId = result.getInt("id")
        val sizes = mutableListOf<SizeAvailability>()

        sizeQuery.setInt(1, productId)
        val sizeResult = sizeQuery.executeQuery()
        while (sizeResult.next()) {
            sizes.add(
                SizeAvailability(
                    size = sizeResult.getString("size"),
                    quantity = sizeResult.getInt("quantity")
                )
            )
        }
        sizeResult.close()

        products.add(
            Product(
                id = productId,
                category = result.getString("category") ?: "",
                subcategory = result.getString("subcategory") ?: "",
                image = result.getString("image") ?: "",
                name = result.getString("name") ?: "",
                manufacturer = result.getString("manufacturer") ?: "",
                description = result.getString("description") ?: "",
                composition = result.getString("composition") ?: "",
                price = result.getInt("price"),
                stock = result.getInt("stock"),
                sizes = sizes
            )
        )
    }

    sizeQuery.close()
    result.close()
    return products
}