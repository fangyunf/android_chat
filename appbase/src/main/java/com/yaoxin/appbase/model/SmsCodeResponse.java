package com.yaoxin.appbase.model;

/**
 * /customer/smsCode 成功时 data 解密后的 JSON。
 * type: 0 已直接发短信；1 需图形验证（image 为验证码图地址）；2 网易易盾行为验证
 */
public class SmsCodeResponse {
    public int type;
    public String image;
    /** 易盾业务 ID，接口可能下发；为空时用本地兜底 */
    public String captchaId;
}
