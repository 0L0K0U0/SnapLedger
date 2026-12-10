package com.example.domain

object CategorySuggester {
    private val rules: List<Pair<String, List<String>>> = listOf(
        "充值转账" to listOf(
            "top up", "top-up", "topup", "reload", "wallet reload", "duitnow transfer",
            "self transfer", "充值", "加额", "转账", "tambah nilai"
        ),
        "交通" to listOf(
            "grab", "indrive", "maxim", "airasia ride", "mrt", "lrt", "ktm", "erl",
            "rapidkl", "prasarana", "rfid", "paydirect", "highway", "toll", "plus", "petrol", "shell", "petronas",
            "caltex", "bhp", "petron", "parking", "park", "valet", "dbkl", "mbpj",
            "flexi parking", "smart selangor", "打车", "搭车", "地铁", "轻快铁", "油费",
            "汽油", "过路费", "过路", "大道", "停车", "泊车", "车费", "车资"
        ),
        "餐饮" to listOf(
            "mamak", "kopitiam", "restoran", "restaurant", "cafe", "coffee", "tea",
            "starbucks", "zus", "gigi coffee", "kenangan", "tealive", "chagee", "mixue",
            "bistro", "nasi", "roti", "mee", "laksa", "kfc", "mcdonald", "mcd",
            "burger king", "pizza", "sushi", "ramen", "hawker", "bakery", "cake",
            "grabfood", "foodpanda", "shopeefood", "eat", "makan", "kedai makan",
            "餐饮", "茶室", "餐", "饭", "午餐", "晚餐", "早餐", "宵夜", "咖啡",
            "奶茶", "喝茶", "吃", "美食", "火锅", "面"
        ),
        "日用" to listOf(
            "99 speedmart", "speedmart", "kk mart", "kk super", "7-eleven", "7eleven",
            "mynews", "familymart", "jaya grocer", "village grocer", "lotus", "aeon",
            "giant", "mydin", "econsave", "nsk", "hero market", "supermarket", "grocer",
            "mart", "超市", "便利店", "日用", "买菜", "杂货", "洗漱"
        ),
        "购物" to listOf(
            "shopee", "lazada", "tiktok shop", "uniqlo", "h&m", "zara", "padini",
            "mr diy", "mr.diy", "daiso", "ikea", "watsons", "guardian", "watson",
            "decathlon", "apple", "harvey norman", "senheng", "mall", "pavilion",
            "mid valley", "klcc", "sunway", "购物", "网购", "衣服", "鞋", "数码", "买"
        ),
        "医疗" to listOf(
            "clinic", "klinik", "hospital", "medical", "pharmacy", "caring",
            "big pharmacy", "alpro", "health", "dental", "doctor", "诊所", "医院",
            "药房", "买药", "看病", "牙科", "体检"
        ),
        "居住" to listOf(
            "tnb", "tenaga", "syabas", "air selangor", "indah water", "unifi", "time",
            "maxis", "celcom", "digi", "u mobile", "umobile", "yes 5g", "rent", "sewa",
            "maintenance", "condo", "房租", "水费", "电费", "网费", "话费", "物业"
        ),
        "娱乐" to listOf(
            "gsc", "tgv", "cinema", "mbo", "spotify", "netflix", "disney", "youtube",
            "steam", "playstation", "nintendo", "karaoke", "bowling", "gym",
            "电影", "游戏", "会员", "娱乐", "旅游", "机票", "酒店"
        )
    )

    fun suggest(
        merchantOrText: String,
        type: TransactionType = TransactionType.EXPENSE
    ): String {
        if (type == TransactionType.TRANSFER) return "充值转账"
        val lower = merchantOrText.lowercase()
        if (type == TransactionType.INCOME) {
            return when {
                lower.contains("salary") || lower.contains("gaji") || lower.contains("工资") -> "工资"
                lower.contains("refund") || lower.contains("退款") -> "退款"
                lower.contains("bonus") || lower.contains("奖金") -> "奖金"
                else -> "收款"
            }
        }
        for ((category, keywords) in rules) {
            if (category == "充值转账") continue
            if (keywords.any { lower.contains(it) }) {
                return category
            }
        }
        return "其他"
    }
}
