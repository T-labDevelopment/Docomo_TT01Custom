package jp.tlab.tt01;
public final class RegistrationRulesTest{
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(RegistrationRules.valid("無線機",96));check(!RegistrationRules.valid("",96));check(!RegistrationRules.valid("a\nb",96));
        check(!RegistrationRules.valid("あ".repeat(33),96));check(RegistrationRules.valid("あ".repeat(32),96));
        check(RegistrationRules.approval("https://webtrx.live/register"));
        check(RegistrationRules.approval("https://webtrx.live/register?code=ABCD"));
        for(String s:new String[]{"http://webtrx.live/register","https://webtrx.live.evil/register","https://webtrx.live/register/other","https://webtrx.live/register?x=1#f","https://webtrx.live@evil.test/register"})check(!RegistrationRules.approval(s));
        check(RegistrationRules.encode("A +/あ").equals("A%20%2B%2F%E3%81%82"));
        check(RegistrationRules.interval(1)&&RegistrationRules.interval(60)&&!RegistrationRules.interval(0)&&!RegistrationRules.interval(61));
        check(RegistrationRules.retryStatus(429)&&RegistrationRules.retryStatus(503)&&!RegistrationRules.retryStatus(403));
        System.out.println("RegistrationRules tests PASS");
    }
}
