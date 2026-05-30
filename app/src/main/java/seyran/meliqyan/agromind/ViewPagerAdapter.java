package seyran.meliqyan.agromind;
// a
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

public class ViewPagerAdapter extends FragmentStateAdapter {

    public ViewPagerAdapter(@NonNull FragmentActivity fa) {
        super(fa);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        switch (position) {
            case 0:
                return new MapFragment();
            case 1:
                return new MainPageFragment();
            case 2:
                return new PlantAnalysisFragment();
            case 3:
                return new AIFragment();
            case 4:
                return new ProfileFragment();
            default:
                return new MainPageFragment();
        }
    }

    @Override
    public int getItemCount() {
        return 5;
    }
}