package dev.jason.gboardpatches.extension.toprowswipe;

import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

/** Keeps each provider transaction small regardless of the user-selected storage quota. */
public final class QuickJsStorageTransfer {
    public static final String CHUNKED = "chunked";
    private static final String DESCRIPTOR = "gboard.snippets.StorageSnapshot";
    private static final int READ = IBinder.FIRST_CALL_TRANSACTION;
    private static final int CHUNK_CHARS = 16 * 1024;

    private QuickJsStorageTransfer() {}

    public static void put(Bundle bundle, String key, String json) {
        if (json.length() <= CHUNK_CHARS) {
            bundle.putString(key, json);
            return;
        }
        // The receiver holds a reference to one immutable snapshot, including on retries.
        bundle.putBinder(key + ".source", new Binder() {
            @Override protected boolean onTransact(int code, Parcel request, Parcel reply, int flags)
                    throws RemoteException {
                if (code != READ || reply == null) return super.onTransact(code, request, reply, flags);
                request.enforceInterface(DESCRIPTOR);
                int start = request.readInt();
                if (start < 0 || start >= json.length()) return false;
                int end = start + Math.min(CHUNK_CHARS, json.length() - start);
                if (end < json.length() && Character.isHighSurrogate(json.charAt(end - 1))) end--;
                reply.writeNoException();
                reply.writeString(json.substring(start, end));
                return true;
            }
        });
        bundle.putInt(key + ".length", json.length());
    }

    public static String get(Bundle bundle, String key) {
        if (bundle == null) return null;
        if (!bundle.containsKey(key + ".length")) return bundle.getString(key);
        int length = bundle.getInt(key + ".length");
        IBinder source = bundle.getBinder(key + ".source");
        if (length <= 0 || source == null) return null;
        StringBuilder out = new StringBuilder(Math.min(length, CHUNK_CHARS));
        while (out.length() < length) {
            if (Thread.currentThread().isInterrupted()) return null;
            Parcel request = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                request.writeInterfaceToken(DESCRIPTOR);
                request.writeInt(out.length());
                if (!source.transact(READ, request, reply, 0)) return null;
                reply.readException();
                String part = reply.readString();
                int expected = Math.min(CHUNK_CHARS, length - out.length());
                if (part == null || part.length() > expected || part.length() < expected - 1
                        || part.isEmpty()) return null;
                out.append(part);
            } catch (RemoteException | RuntimeException unavailable) {
                return null;
            } finally {
                reply.recycle();
                request.recycle();
            }
        }
        return out.toString();
    }
}
