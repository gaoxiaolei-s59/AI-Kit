package org.puregxl.ragent.chat;

import okhttp3.Call;

import java.util.concurrent.CancellationException;

public final class StreamCancellation {

    private boolean cancelled;
    private Call activeCall;

    public void cancel() {
        Call call;
        synchronized (this) {
            if (cancelled) {
                return;
            }
            cancelled = true;
            call = activeCall;
        }
        if (call != null) {
            call.cancel();
        }
    }

    public synchronized boolean isCancelled() {
        return cancelled;
    }

    public void checkCancelled() {
        if (isCancelled()) {
            throw new CancellationException("流式聊天已取消");
        }
    }

    synchronized void attach(Call call) {
        checkCancelled();
        activeCall = call;
    }

    synchronized void detach(Call call) {
        if (activeCall == call) {
            activeCall = null;
        }
    }
}
