package ar.edu.davinci.fogon;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements ApiRequest.Listener, UserData.Listener {
    private static final String STATE_CATEGORY = "selectedCategory";

    // The download outlives a rotation, so its state and the visible screen are kept here.
    private static boolean remoteLoading = false;
    private static MainActivity visible = null;

    public String selectedCategory = null;
    public String searchQuery = "";

    // True when there is no signed in user and this screen only redirects to the login.
    private boolean redirected = false;

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (redirected) return;
        Recipe created = BottomNav.handleNewRecipeResult(this, requestCode, resultCode, data);
        if (created == null) return;

        // Clear the filters so the new recipe is visible at the top of the list.
        selectedCategory = null;
        EditText searchInput = findViewById(R.id.searchInput);
        searchInput.setText("");
        render();
    }

    private void openRecipe(Recipe recipe) {
        Intent intent = new Intent(this, RecipeDetailActivity.class);
        intent.putExtra(RecipeDetailActivity.EXTRA_RECIPE, recipe);
        startActivity(intent);
    }

    public void retryLoad(View view) {
        loadData();
    }

    public void confirmLogout(View view) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.logout_title)
                .setMessage(R.string.logout_message)
                .setPositiveButton(R.string.logout_confirm, (dialog, which) -> logout())
                .setNegativeButton(R.string.logout_cancel, null)
                .show();
    }

    private void logout() {
        FirebaseAuth.getInstance().signOut();
        UserData.clear();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    // Loads only what is missing: the downloaded recipes and/or the data of the user.
    private void loadData() {
        showStatus(true, R.string.home_loading);
        if (!RecipeRepository.isLoaded() && !remoteLoading) {
            remoteLoading = true;
            new ApiRequest(this).execute(getString(R.string.recipes_url));
        }
        UserData.load(this);
    }

    // The callbacks go to the screen that is visible now, which may not be the one that started the request.
    @Override
    public void onRecipesLoaded(RecipesResponse response) {
        remoteLoading = false;
        RecipeRepository.setRemoteRecipes(response.getRecipes());
        if (visible != null) visible.showHomeIfReady();
    }

    @Override
    public void onRecipesError() {
        remoteLoading = false;
        if (visible != null) visible.showLoadError();
    }

    @Override
    public void onUserDataLoaded() {
        showHomeIfReady();
    }

    @Override
    public void onUserDataError() {
        showLoadError();
    }

    // The home content is shown only when both the recipes and the user data are ready.
    private void showHomeIfReady() {
        if (!RecipeRepository.isLoaded() || !UserData.isLoaded()) return;
        findViewById(R.id.statusView).setVisibility(View.GONE);
        render();
    }

    private void showLoadError() {
        if (RecipeRepository.isLoaded() && UserData.isLoaded()) return;
        showStatus(false, R.string.home_error);
    }

    private void showStatus(boolean loading, int messageRes) {
        findViewById(R.id.statusView).setVisibility(View.VISIBLE);
        findViewById(R.id.statusProgress).setVisibility(loading ? View.VISIBLE : View.GONE);
        findViewById(R.id.retryButton).setVisibility(loading ? View.GONE : View.VISIBLE);
        TextView statusText = findViewById(R.id.statusText);
        statusText.setText(messageRes);
    }

    private void render() {
        renderFeatured();
        renderCategories();
        renderRecipes(filterRecipes());
    }

    private List<Recipe> filterRecipes() {
        List<Recipe> result = new ArrayList<>();
        for (Recipe recipe : RecipeRepository.getAll()) {
            boolean categoryMatches = selectedCategory == null || selectedCategory.equals(recipe.getCategory());
            if (categoryMatches && matchesSearch(recipe)) result.add(recipe);
        }
        return result;
    }

    private boolean matchesSearch(Recipe recipe) {
        String query = normalize(searchQuery);
        if (query.isEmpty()) return true;
        if (normalize(recipe.getName()).contains(query)) return true;
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (normalize(ingredient.getSingular()).contains(query)) return true;
            if (normalize(ingredient.getPlural()).contains(query)) return true;
        }
        return false;
    }

    // Lowercase and without accents, so "salteñas" matches "saltenas" and "chipá" matches "chipa".
    private String normalize(String text) {
        if (text == null) return "";
        String decomposed = Normalizer.normalize(text.trim().toLowerCase(Locale.getDefault()), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "");
    }

    private void setupSearch() {
        EditText searchInput = findViewById(R.id.searchInput);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString();
                if (isReady()) renderRecipes(filterRecipes());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void renderCategories() {
        LinearLayout container = findViewById(R.id.categoryContainer);
        container.removeAllViews();
        container.addView(createCategoryChip(getString(R.string.home_all_categories), null));
        for (String category : RecipeRepository.getCategories()) {
            container.addView(createCategoryChip(category, category));
        }
    }

    private Button createCategoryChip(String label, String category) {
        boolean selected = category == null ? selectedCategory == null : category.equals(selectedCategory);

        Button chip = new Button(this);
        chip.setText(label);
        chip.setAllCaps(false);
        chip.setStateListAnimator(null);
        chip.setMinWidth(0);
        chip.setMinimumWidth(0);
        chip.setMinHeight(0);
        chip.setMinimumHeight(0);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
        chip.setTextColor(ContextCompat.getColor(this, selected ? R.color.white : R.color.ink));
        chip.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        int padding = dimen(R.dimen.chip_padding);
        chip.setPadding(padding, 0, padding, 0);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dimen(R.dimen.chip_height)
        );
        params.setMarginEnd(dimen(R.dimen.card_gap));
        chip.setLayoutParams(params);

        chip.setOnClickListener(v -> {
            selectedCategory = category;
            renderCategories();
            renderRecipes(filterRecipes());
        });
        return chip;
    }

    private void renderFeatured() {
        Recipe recipe = RecipeRepository.getFeatured();
        View card = findViewById(R.id.featuredCard);
        if (recipe == null) {
            card.setVisibility(View.GONE);
            return;
        }
        card.setVisibility(View.VISIBLE);
        card.setClipToOutline(true);
        card.setOnClickListener(v -> openRecipe(recipe));

        TextView name = findViewById(R.id.featuredName);
        name.setText(recipe.getName());

        TextView meta = findViewById(R.id.featuredMeta);
        meta.setText(getString(
                R.string.featured_meta,
                RecipeFormat.time(this, recipe.getMinutes()),
                recipe.getDifficulty().toLowerCase(Locale.getDefault()),
                recipe.getServings(),
                recipe.getServingName(recipe.getServings())
        ));

        ImageView image = findViewById(R.id.featuredImage);
        if (recipe.hasImage()) ImageDownloader.load(image, recipe.getImageUrl());
    }

    private boolean isFiltering() {
        return selectedCategory != null || !normalize(searchQuery).isEmpty();
    }

    private void renderRecipes(List<Recipe> recipes) {
        LinearLayout container = findViewById(R.id.recipesContainer);
        container.removeAllViews();

        boolean showFeatured = RecipeRepository.getFeatured() != null && !isFiltering();
        findViewById(R.id.featuredCard).setVisibility(showFeatured ? View.VISIBLE : View.GONE);

        TextView count = findViewById(R.id.recipesCount);
        count.setText(getResources().getQuantityString(R.plurals.home_recipes_count, recipes.size(), recipes.size()));

        if (recipes.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.home_empty);
            empty.setTextColor(ContextCompat.getColor(this, R.color.muted));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            empty.setPadding(0, dimen(R.dimen.section_spacing), 0, 0);
            container.addView(empty);
            return;
        }

        for (Recipe recipe : recipes) {
            container.addView(createRecipeCard(recipe));
        }
    }

    private View createRecipeCard(Recipe recipe) {
        int padding = dimen(R.dimen.card_padding);
        int gap = dimen(R.dimen.step_gap);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(R.drawable.bg_surface_card);
        card.setPadding(padding, padding, padding, padding);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.topMargin = dimen(R.dimen.card_gap);
        card.setLayoutParams(cardParams);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> openRecipe(recipe));

        ImageView thumb = new ImageView(this);
        thumb.setBackgroundResource(R.drawable.bg_thumb);
        thumb.setClipToOutline(true);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (recipe.hasImage()) {
            ImageDownloader.load(thumb, recipe.getImageUrl());
        } else {
            thumb.setScaleType(ImageView.ScaleType.CENTER);
            thumb.setImageResource(R.drawable.ic_photo_placeholder);
        }
        int thumbSize = dimen(R.dimen.thumb_size);
        card.addView(thumb, new LinearLayout.LayoutParams(thumbSize, thumbSize));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textsParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1
        );
        textsParams.setMarginStart(gap);
        textsParams.setMarginEnd(gap);
        card.addView(texts, textsParams);

        TextView name = new TextView(this);
        name.setText(recipe.getName());
        name.setTextColor(ContextCompat.getColor(this, R.color.ink));
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_subtitle));
        name.setTypeface(Typeface.DEFAULT_BOLD);
        texts.addView(name);

        TextView meta = new TextView(this);
        meta.setText(RecipeFormat.meta(this, recipe));
        meta.setTextColor(ContextCompat.getColor(this, R.color.muted));
        meta.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        texts.addView(meta);

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(chevron);

        return card;
    }

    private int dimen(int res) {
        return getResources().getDimensionPixelSize(res);
    }

    /**
     * Sends a screen that was restored without its data (for example after the process was killed) to the home,
     * which takes care of the login and of loading the data.
     */
    public static void openHome(Activity activity) {
        Intent intent = new Intent(activity, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        activity.startActivity(intent);
        activity.finish();
    }

    private boolean isReady() {
        return RecipeRepository.isLoaded() && UserData.isLoaded();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            redirected = true;
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        visible = this;
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        BottomNav.setup(this, BottomNav.Tab.HOME);
        setupSearch();
        if (savedInstanceState != null) selectedCategory = savedInstanceState.getString(STATE_CATEGORY);

        if (isReady()) {
            findViewById(R.id.statusView).setVisibility(View.GONE);
        } else {
            loadData();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        UserData.detach(this);
        if (visible == this) visible = null;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_CATEGORY, selectedCategory);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // A recipe may have been created from another screen.
        if (!redirected && isReady()) render();
    }
}
