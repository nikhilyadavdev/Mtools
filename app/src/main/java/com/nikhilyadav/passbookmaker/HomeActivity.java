package com.nikhilyadav.passbookmaker;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.update.UpdateManager;

/** Home screen: a tools grid built exclusively from ToolRegistry. */
public class HomeActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        GridLayout grid = findViewById(R.id.tools_grid);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (final ToolSpec tool : ToolRegistry.tools()) {
            View card = inflater.inflate(R.layout.item_tool_card, grid, false);

            TextView title = card.findViewById(R.id.tool_title);
            TextView subtitle = card.findViewById(R.id.tool_subtitle);
            ImageView icon = card.findViewById(R.id.tool_icon);
            FrameLayout tile = card.findViewById(R.id.tool_icon_tile);

            title.setText(tool.title());
            subtitle.setText(tool.subtitle());
            icon.setImageResource(tool.iconRes());
            icon.setColorFilter(getColor(tool.accentRes()));
            int accent = tool.accentRes();
            int tileBg;
            if (accent == R.color.green) {
                tileBg = R.drawable.bg_icon_green;
            } else if (accent == R.color.orange) {
                tileBg = R.drawable.bg_icon_orange;
            } else {
                tileBg = R.drawable.bg_icon_blue;
            }
            tile.setBackgroundResource(tileBg);

            card.setContentDescription(tool.title() + ". " + tool.subtitle());
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(HomeActivity.this, tool.target()));
                }
            });
            grid.addView(card);
        }

        TextView versionBadge = findViewById(R.id.home_version_badge);
        String versionName = installedVersion();
        if (versionBadge != null && !versionName.isEmpty()) {
            versionBadge.setText("v" + versionName);
        }
        UpdateManager.checkOnLaunch(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateManager.onResume(this);
    }

    @Override
    protected void onDestroy() {
        UpdateManager.onDestroy(this);
        super.onDestroy();
    }

    private String installedVersion() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return name == null ? "" : name.trim();
        } catch (Exception e) {
            return "";
        }
    }
}
