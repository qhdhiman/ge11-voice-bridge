package com.kugou.auto.proxy.result;

import android.os.Parcel;
import android.os.Parcelable;

/** 整型结果。字段顺序：int errorCode, String errorMsg, int data。 */
public class IntResult extends Result implements Parcelable {

    private int data;

    public IntResult(int data) {
        super(0, null);
        this.data = data;
    }

    public IntResult(int errorCode, String errorMsg) {
        super(errorCode, errorMsg);
    }

    protected IntResult(Parcel in) {
        super(in.readInt(), in.readString());
        this.data = in.readInt();
    }

    public int getData() {
        return data;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(errorCode);
        dest.writeString(errorMsg);
        dest.writeInt(data);
    }

    public static final Creator<IntResult> CREATOR = new Creator<IntResult>() {
        @Override
        public IntResult createFromParcel(Parcel in) {
            return new IntResult(in);
        }

        @Override
        public IntResult[] newArray(int size) {
            return new IntResult[size];
        }
    };
}
