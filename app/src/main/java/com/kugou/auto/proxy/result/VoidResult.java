package com.kugou.auto.proxy.result;

import android.os.Parcel;
import android.os.Parcelable;

/** 无数据的成功结果。字段顺序：int errorCode, String errorMsg。 */
public class VoidResult extends Result implements Parcelable {

    public static final VoidResult VoidResultNoError = new VoidResult();

    public VoidResult() {
        this(0, null);
    }

    public VoidResult(int errorCode, String errorMsg) {
        super(errorCode, errorMsg);
    }

    protected VoidResult(Parcel in) {
        super(in.readInt(), in.readString());
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(errorCode);
        dest.writeString(errorMsg);
    }

    public static final Creator<VoidResult> CREATOR = new Creator<VoidResult>() {
        @Override
        public VoidResult createFromParcel(Parcel in) {
            return new VoidResult(in);
        }

        @Override
        public VoidResult[] newArray(int size) {
            return new VoidResult[size];
        }
    };
}
