package com.kugou.auto.proxy.result;

import android.os.Parcel;
import android.os.Parcelable;

import com.kugou.auto.proxy.KgMusic;

/** 带单曲信息的返回结果。字段顺序：int errorCode, String errorMsg, Parcelable KgMusic data。 */
public class KgMusicResult extends Result implements Parcelable {

    private KgMusic data;

    public KgMusicResult(KgMusic data) {
        super(0, null);
        this.data = data;
    }

    public KgMusicResult(int errorCode, String errorMsg) {
        super(errorCode, errorMsg);
    }

    protected KgMusicResult(Parcel in) {
        super(in.readInt(), in.readString());
        this.data = in.readParcelable(KgMusic.class.getClassLoader());
    }

    public KgMusic getData() {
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
        dest.writeParcelable(data, flags);
    }

    public static final Creator<KgMusicResult> CREATOR = new Creator<KgMusicResult>() {
        @Override
        public KgMusicResult createFromParcel(Parcel in) {
            return new KgMusicResult(in);
        }

        @Override
        public KgMusicResult[] newArray(int size) {
            return new KgMusicResult[size];
        }
    };
}
