package seyran.meliqyan.agromind;

import android.graphics.Canvas;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import java.util.ArrayList;

public class MainPageFragment extends Fragment {

    private RecyclerView rvLocations;
    private TextView tvEmpty, tvTitle;
    private LocationAdapter adapter;
    private SharedViewModel viewModel;

    public MainPageFragment() { }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_main_page, container, false);

        tvTitle = view.findViewById(R.id.tvTitle);
        rvLocations = view.findViewById(R.id.rvLocations);
        tvEmpty = view.findViewById(R.id.tvEmpty);

        rvLocations.setLayoutManager(new LinearLayoutManager(getContext()));
        
        viewModel = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);

        adapter = new LocationAdapter(new ArrayList<>(), 
            location -> {
                viewModel.selectLocation(location);
                ViewPager2 viewPager = getActivity().findViewById(R.id.viewPager);
                if (viewPager != null) {
                    viewPager.setCurrentItem(0, true);
                }
            },
            position -> {
                viewModel.removeLocation(position);
            },
            viewModel
        );
        rvLocations.setAdapter(adapter);

        viewModel.getLocations().observe(getViewLifecycleOwner(), locations -> {
            if (locations == null || locations.isEmpty()) {
                tvEmpty.setVisibility(View.VISIBLE);
                rvLocations.setVisibility(View.GONE);
                adapter.updateList(new ArrayList<>());
            } else {
                tvEmpty.setVisibility(View.GONE);
                rvLocations.setVisibility(View.VISIBLE);
                adapter.updateList(locations);
            }
        });

        viewModel.getAppLanguage().observe(getViewLifecycleOwner(), lang -> {
            boolean isRu = "Russian".equals(lang);
            tvTitle.setText(isRu ? "Ваши сохраненные локации" : "Your Saved Locations");
            tvEmpty.setText(isRu ? "Локации пока не добавлены." : "No locations added yet.");
        });


        ItemTouchHelper.SimpleCallback swipeCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getBindingAdapterPosition();
                adapter.revealDelete(position);
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState, boolean isCurrentlyActive) {
                float maxSwipe = -300f;
                float translationX = Math.max(dX, maxSwipe);
                
                LocationAdapter.ViewHolder holder = (LocationAdapter.ViewHolder) viewHolder;
                holder.deleteLayout.setVisibility(View.VISIBLE);
                holder.mainLayout.setTranslationX(translationX);
            }
        };

        new ItemTouchHelper(swipeCallback).attachToRecyclerView(rvLocations);

        return view;
    }
}