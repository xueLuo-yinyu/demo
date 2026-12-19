# 金融业务系统安全规范

## 敏感信息

- 日志中严禁输出未脱敏的银行卡号、身份证号、CVV、支付密码

## 金额

- 金额计算只使用 `BigDecimal`
- 严禁使用 `Double`、`Float`
- 除法必须指定 `RoundingMode.HALF_UP`
