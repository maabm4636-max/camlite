// camlite-version: 7
package com.example.camlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/* Lists the videos and photos saved by CamLite. Tap to open, long-press to delete. */
public class ClipsActivity extends Activity {

    private static final class Item {
        Uri uri;
        String name;
        String mime;
        long added;
    }

    private final ArrayList<Item> items = new ArrayList<Item>();
    private ArrayAdapter<String> adapter;
    private final ArrayList<String> labels = new ArrayList<String>();
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);
        int pad = Ui.dp(this, 12);
        root.setPadding(pad, pad * 2, pad, pad);

        TextView back = Ui.pill(this, Strings.BACK, Theme.PANEL);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(back, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        empty = new TextView(this);
        empty.setText(Strings.NO_CLIPS);
        empty.setTextColor(Theme.MUTED);
        empty.setTextSize(Theme.TEXT_SP);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, pad * 3, 0, 0);
        root.addView(empty, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        ListView list = new ListView(this);
        list.setDividerHeight(1);
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView t = (TextView) super.getView(position, convertView, parent);
                t.setTextColor(Theme.TEXT);
                t.setMinHeight(Ui.dp(ClipsActivity.this, Theme.TOUCH_DP));
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                open(items.get(position));
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> p, View v, int position, long id) {
                confirmDelete(items.get(position));
                return true;
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        items.clear();
        query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/CamLite%", "video/mp4");
        query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/CamLite%", "image/jpeg");
        Collections.sort(items, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) {
                return a.added < b.added ? 1 : (a.added > b.added ? -1 : 0);
            }
        });
        labels.clear();
        for (int i = 0; i < items.size(); i++) {
            labels.add(items.get(i).name);
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void query(Uri base, String pathLike, String mime) {
        Cursor c = null;
        try {
            String sel;
            String[] args;
            if (Build.VERSION.SDK_INT >= 29) {
                sel = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?";
                args = new String[] { pathLike };
            } else {
                sel = MediaStore.MediaColumns.DATA + " LIKE ?";
                args = new String[] { "%/CamLite/%" };
            }
            c = getContentResolver().query(base,
                    new String[] { MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                            MediaStore.MediaColumns.DATE_ADDED },
                    sel, args, null);
            if (c == null) return;
            while (c.moveToNext()) {
                Item it = new Item();
                it.uri = ContentUris.withAppendedId(base, c.getLong(0));
                it.name = c.getString(1);
                it.added = c.getLong(2);
                it.mime = mime;
                items.add(it);
            }
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
        } finally {
            if (c != null) c.close();
        }
    }

    private void open(Item it) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(it.uri, it.mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete(final Item it) {
        new AlertDialog.Builder(this)
                .setTitle(Strings.DELETE_TITLE)
                .setMessage(it.name)
                .setPositiveButton(Strings.DELETE, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        try {
                            ContentResolver cr = getContentResolver();
                            cr.delete(it.uri, null, null);
                        } catch (Exception e) {
                            Toast.makeText(ClipsActivity.this, e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                        load();
                    }
                })
                .setNegativeButton(Strings.CANCEL, null)
                .show();
    }
}
