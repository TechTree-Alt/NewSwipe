package com.alternative_studios.newswipe.clipboard;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.PersistableBundle;

/**
 * 서식을 지키며 붙여 넣는 동안만 시스템 클립보드를 빌린다. {@link #put}으로 붙여 넣을 글을 담고, 앱에 붙여넣기를 시킨 뒤
 * {@link #restoreLater}를 부르면 잠시 뒤 원래 내용으로 되돌린다. 그사이 사용자가 새로 복사했으면 되돌리지 않는다.
 * 메인 스레드에서만 쓴다.
 */
public final class ClipSwap {
    /**
     * 붙여넣기를 시킨 뒤 되돌리기까지의 시간. 앱이 클립보드를 언제 읽는지는 알 수 없다: 너무 일찍 되돌리면 앱이
     * 원래 내용을 붙여 넣고, 너무 늦으면 사용자가 곧바로 붙여 넣을 때 고른 항목이 다시 나온다.
     */
    public static final long RESTORE_MS = 500;
    /** 키보드가 담은 클립보드라는 표시 (붙여 넣으려고 담은 글과 되돌린 내용 모두). */
    private static final String OWN_EXTRA = "com.alternative_studios.newswipe.CLIP_SWAP";
    private static final String SENSITIVE_EXTRA = "android.content.extra.IS_SENSITIVE";

    private final Context context;
    private final ClipboardManager clipboard;
    private final Handler main;
    private final Runnable onRestoreFailed;
    private final Runnable restore = this::restoreNow;
    /** 빌려 쓰는 중인지와, 그 전의 내용 (비어 있었으면 null). */
    private boolean borrowed;
    private ClipData previous;
    /** 기록에 저장한 이미지의 원래 주소와 이 앱이 건네는 주소. */
    private Uri imageSource, imageCopy;

    public ClipSwap(Context context, ClipboardManager clipboard, Handler main, Runnable onRestoreFailed) {
        this.context = context;
        this.clipboard = clipboard;
        this.main = main;
        this.onRestoreFailed = onRestoreFailed;
    }

    /** 키보드가 담거나 되돌린 내용이면 true: 새로 복사한 것이 아니므로 칩으로 띄우거나 기록에 넣지 않는다. */
    public static boolean isOwn(ClipData clip) {
        PersistableBundle extras = clip == null || clip.getDescription() == null ? null : clip.getDescription().getExtras();
        return extras != null && extras.getBoolean(OWN_EXTRA, false);
    }

    /** 시스템 클립보드를 빌려 쓰는 중인지 (아직 되돌리지 않았다). */
    public boolean borrowed() {
        return borrowed;
    }

    /** 사용자가 복사해 둔 내용 (빌려 쓰는 동안에는 되돌릴 내용). 비었으면 null. */
    public ClipData userClip() {
        return borrowed ? previous : clipboard.getPrimaryClip();
    }

    /** 다른 앱이 복사한 이미지(source)를 기록에 저장했고, 이 앱의 주소(copy)로 건넬 수 있다. */
    public void rememberImage(Uri source, Uri copy) {
        imageSource = source;
        imageCopy = copy;
    }

    /**
     * 붙여 넣을 글을 클립보드에 담는다. 지금 클립보드가 이미 그 글이면 그대로 둔다. 담지 못했으면 false.
     * 원래 내용을 읽지 못하면 되돌릴 수 없으므로 담지 않는다.
     */
    public boolean put(String text, String html, boolean sensitive) {
        main.removeCallbacks(restore);
        boolean first = !borrowed;
        try {
            ClipData now = clipboard.getPrimaryClip();
            if (borrowed && !isOwn(now)) {   // 그사이 사용자가 새로 복사했다: 이제 그 내용을 되돌린다
                forget();
                first = true;
            }
            if (matches(now, text, html)) return true;
            if (first) {
                previous = restorable(now);
                borrowed = true;
            }
            ClipData clip = html != null ? ClipData.newHtmlText("NewSwipe", text, html) : ClipData.newPlainText("NewSwipe", text);
            markOwn(clip, sensitive);
            clipboard.setPrimaryClip(clip);
            return true;
        } catch (RuntimeException e) {
            if (first) forget();
            else restoreLater();
            return false;
        }
    }

    /** 앱에 붙여넣기를 시켰다: 빌려 쓰는 중이면 잠시 뒤 되돌린다. */
    public void restoreLater() {
        main.removeCallbacks(restore);
        if (borrowed) main.postDelayed(restore, RESTORE_MS);
    }

    /** 빌려 쓰는 중이면 지금 되돌린다. 그사이 다른 내용이 들어왔으면 그대로 둔다. */
    public void restoreNow() {
        main.removeCallbacks(restore);
        if (!borrowed) return;
        ClipData back = previous;
        borrowed = false;
        previous = null;
        try {
            if (!isOwn(clipboard.getPrimaryClip())) return;
            if (back == null) {
                clipboard.clearPrimaryClip();
            } else {
                markOwn(back, false);
                clipboard.setPrimaryClip(back);
            }
        } catch (RuntimeException e) {
            onRestoreFailed.run();   // 원래 앱이 준 읽기 권한이 사라진 파일 등
        }
    }

    /** 사용자가 새로 복사했다: 되돌리지 않는다. */
    public void forget() {
        main.removeCallbacks(restore);
        borrowed = false;
        previous = null;
    }

    /**
     * 나중에 다시 담을 수 있는 내용. 다른 앱의 파일은 클립보드가 바뀌는 순간 읽기 권한이 거두어지므로, 기록에 저장해 둔
     * 이미지면 이 앱의 주소로 바꾸고, 아니면 이 앱에 읽기 권한을 따로 남겨 둔다.
     */
    private ClipData restorable(ClipData clip) {
        if (clip == null || clip.getItemCount() == 0) return null;
        Uri only = clip.getItemCount() == 1 ? clip.getItemAt(0).getUri() : null;
        if (only != null && only.equals(imageSource) && hasFile(imageCopy)) {
            return ClipData.newUri(context.getContentResolver(), clip.getDescription().getLabel(), imageCopy);
        }
        for (int i = 0; i < clip.getItemCount(); i++) {
            Uri uri = clip.getItemAt(i).getUri();
            if (uri == null || !"content".equals(uri.getScheme()) || ClipImageProvider.authority(context).equals(uri.getAuthority())) continue;
            try {
                context.grantUriPermission(context.getPackageName(), uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (RuntimeException ignored) {
                // 권한을 남기지 못했다: 되돌릴 때 실패하면 알린다
            }
        }
        return clip;
    }

    private boolean hasFile(Uri copy) {
        String id = ClipImageProvider.idOf(context, copy);
        return id != null && ClipboardHistory.original(ClipboardHistory.imageDir(context.getFilesDir()), id).isFile();
    }

    /** 클립보드가 이미 이 글인지 (기록에는 앞부분만 저장한 긴 글도). */
    private static boolean matches(ClipData clip, String text, String html) {
        if (clip == null || clip.getItemCount() == 0) return false;
        ClipData.Item first = clip.getItemAt(0);
        CharSequence now = first.getText();
        if (first.getUri() != null || now == null || html != null && first.getHtmlText() == null) return false;
        if (text.contentEquals(now)) return true;
        return text.length() == ClipboardHistory.MAX_LENGTH && now.length() > text.length()
                && text.contentEquals(now.subSequence(0, text.length()));
    }

    private static void markOwn(ClipData clip, boolean sensitive) {
        ClipDescription desc = clip.getDescription();
        PersistableBundle extras = desc.getExtras() == null ? new PersistableBundle() : new PersistableBundle(desc.getExtras());
        extras.putBoolean(OWN_EXTRA, true);
        if (sensitive) extras.putBoolean(SENSITIVE_EXTRA, true);
        desc.setExtras(extras);
    }
}
