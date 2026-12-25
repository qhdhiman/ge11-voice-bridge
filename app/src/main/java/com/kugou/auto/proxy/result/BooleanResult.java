package com.kugou.auto.proxy.result;

import android.os.Parcel;
import android.os.Parcelable;

/** 布尔结果。字段顺序：int errorCode, String errorMsg, int data(0/1)。 */
public class BooleanResult extends Result implements Parcelable {

    private boolean data;

    public BooleanResult(int errorCode, String errorMsg) {
        super(errorCode, errorMsg);
    }

    public BooleanResult(boolean data) {
        super(0, null);
        this.data = data;
    }

    protected BooleanResult(Parcel in) {
        super(in.readInt(), in.readString());
        this.data = in.readInt() != 0;
    }

    public boolean getData() {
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
        dest.writeInt(data ? 1 : 0);
    }

    public static final Creator<BooleanResult> CREATOR = new Creator<BooleanResult>() {
        @Override
        public BooleanResult createFromParcel(Parcel in) {
            return new BooleanResult(in);
        }

        @Override
        public BooleanResult[] newArray(int size) {
            return new BooleanResult[size];
        }
    };
}
