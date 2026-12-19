## 菜品数据

候选人可使用以下菜品信息或自行补充。**入库与展示均须使用英文**（下表即为系统中应存储/展示的英文内容）：

| Name                | Description                                                  | Price  | Category        | Protein    | Allergens     | Spice Level | Customization Options                                        |
| ------------------- | ------------------------------------------------------------ | ------ | --------------- | ---------- | ------------- | ----------- | ------------------------------------------------------------ |
| Kung Pao Chicken    | Classic Sichuan dish, chicken stir-fried with peanuts and dried chili | ¥22.00 | Chinese         | Chicken    | Peanuts       | Medium      | —                                                            |
| Caesar Salad        | Fresh romaine lettuce with Parmesan and Caesar dressing      | ¥28.50 | Light Meal      | None       | Dairy, Egg    | None        | Add-ons: Grilled Chicken (+¥6) / Bacon (+¥5) / Avocado (+¥4) |
| Salmon Sashimi Set  | Fresh salmon sashimi with rice and miso soup                 | ¥45.00 | Japanese        | Fish       | Fish          | None        | —                                                            |
| Tomato Pasta        | Classic Italian tomato pasta with fresh basil                | ¥26.50 | Western         | None       | Gluten        | None        | Pasta Type (required): Spaghetti / Fusilli / Penne; Add-ons: Bacon (+¥5) / Cheese (+¥3) |
| Tom Yum Soup        | Thai hot & sour shrimp soup with lemongrass, galangal, lime leaves | ¥32.00 | Southeast Asian | Shrimp     | Shellfish     | Hot         | —                                                            |
| Chicken Quinoa Bowl | Low-fat high-protein grilled chicken with quinoa, avocado, veggies | ¥35.80 | Light Meal      | Chicken    | None          | None        | Base (required): Quinoa / Brown Rice / Mixed Grains          |
| Mapo Tofu           | Sichuan classic, soft tofu with spicy minced meat            | ¥18.00 | Chinese         | Tofu, Pork | Soy           | Medium      | —                                                            |
| Korean Bibimbap     | Stone-pot mixed rice with veggies, fried egg, and chili sauce | ¥30.00 | Korean          | Egg        | Egg, Soy      | Mild        | Add-ons: Cheese (+¥3) / Fried Egg (+¥2) / Beef Slices (+¥8)  |
| Classic Beef Burger | Angus beef patty with lettuce, tomato, onion                 | ¥38.00 | Western         | Beef       | Gluten, Dairy | None        | Bun (required): Plain / Whole Wheat; Sauce (required): Ketchup / Mustard / Mayo / BBQ; Add-ons: Cheese (+¥3) / Bacon (+¥5) / Fried Egg (+¥2) |

> 分类枚举（英文）：`Chinese`、`Western`、`Japanese`、`Light Meal`、`Korean`、`Southeast Asian`。
> 辣度枚举（英文）：`None`、`Mild`、`Medium`、`Hot`。
> 过敏原枚举（英文，固定全集）：`Peanuts`、`Dairy`、`Egg`、`Gluten`、`Soy`、`Fish`、`Shellfish`（海鲜类统一用 `Fish` / `Shellfish`，不单列 `Seafood`，以免偏好标记与菜品标签不匹配）。
> 货币：价格统一使用人民币、精确到分，货币符号保留 `¥`（如 `¥22.50`）；金额展示与计算须避免浮点精度问题。
> 菜品图片资源见附件 `product_image`。