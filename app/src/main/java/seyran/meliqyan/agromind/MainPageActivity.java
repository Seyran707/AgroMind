package seyran.meliqyan.agromind;

import android.os.Bundle;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.widget.ViewPager2;

public class MainPageActivity extends AppCompatActivity {

    ViewPager2 viewPager;
    Button btnMap, btnMain, btnPlant, btnAI, btnProfile;
    SharedViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        viewModel = new ViewModelProvider(this).get(SharedViewModel.class);

        viewModel.getDarkMode().observe(this, isDark -> {
            if (isDark) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            }
        });

        setContentView(R.layout.activity_main_page);

        viewPager = findViewById(R.id.viewPager);
        btnMap = findViewById(R.id.btnMap);
        btnMain = findViewById(R.id.btnMain);
        btnPlant = findViewById(R.id.btnPlant);
        btnAI = findViewById(R.id.btnAI);
        btnProfile = findViewById(R.id.btnProfile);

        ViewPagerAdapter adapter = new ViewPagerAdapter(this);
        viewPager.setAdapter(adapter);

        viewPager.setUserInputEnabled(false);
        viewPager.setOffscreenPageLimit(4);
        viewPager.setCurrentItem(1, false);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                btnMap.setAlpha(position == 0 ? 1f : 0.6f);
                btnMain.setAlpha(position == 1 ? 1f : 0.6f);
                btnPlant.setAlpha(position == 2 ? 1f : 0.6f);
                btnAI.setAlpha(position == 3 ? 1f : 0.6f);
                btnProfile.setAlpha(position == 4 ? 1f : 0.6f);
            }
        });

        btnMap.setOnClickListener(v -> viewPager.setCurrentItem(0, true));
        btnMain.setOnClickListener(v -> viewPager.setCurrentItem(1, true));
        btnPlant.setOnClickListener(v -> viewPager.setCurrentItem(2, true));
        btnAI.setOnClickListener(v -> viewPager.setCurrentItem(3, true));
        btnProfile.setOnClickListener(v -> viewPager.setCurrentItem(4, true));

        viewModel.getAppLanguage().observe(this, lang -> {
        });
    }

    public void switchToTab(int index) {
        if (viewPager != null) {
            viewPager.setCurrentItem(index, true);
        }
    }
}