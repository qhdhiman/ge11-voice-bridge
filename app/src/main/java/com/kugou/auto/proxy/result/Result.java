package com.kugou.auto.proxy.result;

/**
 * 酷狗 SDK 返回结果基类（桥接侧的最小同构实现）。
 *
 * <p>酷狗 AIDL 的 executeAction 成功时，返回的 Bundle 里只放了一个
 * {@code EXECUTE_ACTION_RESULT} 键，值是这些 Result 的 Parcelable 子类。
 * 如果不提供同名类，Bundle.getBoolean() 触发反序列化时会抛
 * BadParcelableException: ClassNotFoundException。
 */
public abstract class Result {

    public final int errorCode;
    public final String errorMsg;

    protected Result(int errorCode, String errorMsg) {
        this.errorCode = errorCode;
        this.errorMsg = errorMsg;
    }

    /** 与原实现一致：errorCode == 0 表示成功。 */
    public final boolean isSuccess() {
        return this.errorCode == 0;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public String getErrorMsg() {
        return errorMsg;
    }
}
