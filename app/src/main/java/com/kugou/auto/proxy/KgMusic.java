package com.kugou.auto.proxy;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * 酷狗当前播放歌曲（桥接侧最小同构实现，仅用于反序列化 AIDL 返回的 KG_MUSIC）。
 *
 * <p>字段顺序必须与酷狗原类一致，否则 Parcel 读取会错位：
 * long id, String musicName, String singerName, long albumId,
 * String albumName, String albumImagePath, long duration。
 */
public class KgMusic implements Parcelable {

    public final long id;
    public final String musicName;
    public final String singerName;
    public final long albumId;
    public final String albumName;
    public final String albumImagePath;
    public final long duration;

    public KgMusic(long id, String musicName, String singerName, long albumId,
                   String albumName, String albumImagePath, long duration) {
        this.id = id;
        this.musicName = musicName;
        this.singerName = singerName;
        this.albumId = albumId;
        this.albumName = albumName;
        this.albumImagePath = albumImagePath;
        this.duration = duration;
    }

    protected KgMusic(Parcel in) {
        this.id = in.readLong();
        this.musicName = in.readString();
        this.singerName = in.readString();
        this.albumId = in.readLong();
        this.albumName = in.readString();
        this.albumImagePath = in.readString();
        this.duration = in.readLong();
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeLong(id);
        dest.writeString(musicName);
        dest.writeString(singerName);
        dest.writeLong(albumId);
        dest.writeString(albumName);
        dest.writeString(albumImagePath);
        dest.writeLong(duration);
    }

    public static final Creator<KgMusic> CREATOR = new Creator<KgMusic>() {
        @Override
        public KgMusic createFromParcel(Parcel in) {
            return new KgMusic(in);
        }

        @Override
        public KgMusic[] newArray(int size) {
            return new KgMusic[size];
        }
    };
}
