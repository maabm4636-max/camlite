package com.example.camlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;

/* S05: list of clips recorded by this app. Tap to play, long-press to delete. */
public class ClipsActivity extends Activity {
    private final ArrayList<String> labels = new ArrayList<String>();
    private final ArrayList<Long> ids = new ArrayList<Long>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int m = Ui.dp(this, Theme.MARGIN_DP);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);
        root.setPadding(m, m, m, m);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.pill(this, Strings.BACK, Theme.PANEL);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        header.addView(back);
        TextView title = new TextView(this);
        title.setText(Strings.CLIPS);
        title.setTextColor(Theme.TEXT);
        title.setTextSize(20);
        title.setPadding(m, 0, 0, 0);
        header.addView(title);
        root.addView(header);

        ListView list = new ListView(this);
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                play(ids.get(position).longValue());
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                confirmDelete(position);
                return true;
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView empty = new TextView(this);
        empty.setText(Strings.NO_CLIPS);
        empty.setTextColor(Theme.MUTED);
        empty.setGravity(Gravity.CENTER);
        root.addView(empty, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        list.setEmptyView(empty);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        labels.clear();
        ids.clear();
        Cursor c = null;
        try {
            c = getContentResolver().query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    new String[] { MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                            MediaStore.Video.Media.DURATION, MediaStore.Video.Media.SIZE },
                    MediaStore.Video.Media.DISPLAY_NAME + " LIKE ?",
                    new String[] { "CamLite_%" },
                    MediaStore.Video.Media.DATE_ADDED + " DESC");
            while (c != null && c.moveToNext()) {
                long id = c.getLong(0);
                String name = c.getString(1);
                long ms = c.getLong(2);
                long bytes = c.getLong(3);
                long secs = ms / 1000;
                String time = (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
                String size = (bytes / (1024 * 1024)) + " MB";
                ids.add(Long.valueOf(id));
                labels.add(name + "\n" + time + "  " + size);
            }
        } catch (Exception e) {
            // show the empty state
        } finally {
            if (c != null) c.close();
        }
        adapter.notifyDataSetChanged();
    }

    private void play(long id) {
        Uri uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "video/mp4");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (Exception e) {
            // no player installed
        }
    }

    private void confirmDelete(final int position) {
        new AlertDialog.Builder(this)
                .setTitle(Strings.DELETE_TITLE)
                .setNegativeButton(Strings.CANCEL, null)
                .setPositiveButton(Strings.DELETE, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Uri uri = ContentUris.withAppendedId(
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, ids.get(position).longValue());
                        try {
                            getContentResolver().delete(uri, null, null);
                        } catch (Exception e) {
                            // ignore
                        }
                        load();
                    }
                })
                .show();
    }
}
