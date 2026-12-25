package com.kugou.auto.proxy.result;

import android.os.Parcel;
import android.os.Parcelable;

/** 长整型结果。字段顺序：int errorCode, String errorMsg, long data。 */
public class LongResult extends Result implements Parcelable {

    private long data;

    public LongResult(long data) {
        super(0, null);
        this.data = data;
    }

    public LongResult(int errorCode, String errorMsg) {
        super(errorCode, errorMsg);
    }

    protected LongResult(Parcel in) {
        super(in.readInt(), in.readString());
        this.data = in.readLong();
    }

    public long getData() {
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
        dest.writeLong(data);
    }

    public static final Creator<LongResult> CREATOR = new Creator<LongResult>() {
        @Override
        public LongResult createFromParcel(Parcel in) {
            return new LongResult(in);
        }

        @Override
        public LongResult[] newArray(int size) {
            return new LongResult[size];
        }
    };
}
