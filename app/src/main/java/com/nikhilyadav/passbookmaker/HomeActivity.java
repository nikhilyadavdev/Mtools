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
            boolean green = tool.accentRes() == R.color.green;
            tile.setBackgroundResource(green ? R.drawable.bg_icon_green : R.drawable.bg_icon_blue);

            card.setContentDescription(tool.title() + ". " + tool.subtitle());
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(HomeActivity.this, tool.target()));
                }
            });
            grid.addView(card);
        }
    }
}
