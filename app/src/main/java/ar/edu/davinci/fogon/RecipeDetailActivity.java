package ar.edu.davinci.fogon;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RecipeDetailActivity extends AppCompatActivity {
    public static final String EXTRA_RECIPE = "recipe";
    private static final String STATE_RECIPE = "recipe";
    private static final String STATE_PORTIONS = "portions";
    private static final String STATE_FAVORITE = "favorite";
    private static final String STATE_COOKED = "cooked";

    public final int MIN_PORTIONS = 1;
    public final int COOKING_REQUEST = 1;

    public Recipe recipe;
    public int portions;

    public boolean isFavorite = false;
    public boolean isCooked = false;

    private int maxPortions() {
        return recipe.getServings() * 4;
    }

    public void startCooking(View view) {
        Bundle bundle = new Bundle();
        bundle.putString(CookingActivity.EXTRA_RECIPE_NAME, recipe.getName());
        bundle.putSerializable(CookingActivity.EXTRA_STEPS, new ArrayList<>(recipe.getSteps()));

        Intent intent = new Intent(this, CookingActivity.class);
        intent.putExtras(bundle);
        startActivityForResult(intent, COOKING_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        // The screen is closing because it was restored without user data.
        if (recipe == null) return;

        if (requestCode != COOKING_REQUEST) return;
        if (resultCode != RESULT_OK) return;
        if (data == null || !data.getBooleanExtra(CookingActivity.EXTRA_COMPLETED, false)) return;

        isCooked = true;
        updateCookingButton();
        saveState();
        Toast.makeText(this, R.string.cooking_done_toast, Toast.LENGTH_LONG).show();
    }

    private void updateCookingButton() {
        Button button = findViewById(R.id.buttonCooking);
        button.setText(isCooked ? R.string.cooking_again : R.string.cooking_start);
    }

    public void goBack(View view) {
        finish();
    }

    public void toggleFavorite(View view) {
        isFavorite = !isFavorite;
        UserData.setFavorite(recipe.getId(), isFavorite);
        updateFavoriteButton();
        int message = isFavorite ? R.string.favorite_added_toast : R.string.favorite_removed_toast;
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void updateFavoriteButton() {
        ImageButton button = findViewById(R.id.buttonFavorite);
        button.setImageResource(isFavorite ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        button.setContentDescription(getString(isFavorite ? R.string.favorite_remove : R.string.favorite_add));
    }

    public void toggleShoppingList(View view) {
        if (ShoppingList.containsRecipe(recipe)) {
            ShoppingList.removeRecipe(recipe);
            updateShoppingButton();
            Toast.makeText(this, R.string.shopping_removed, Toast.LENGTH_SHORT).show();
            return;
        }

        int added = ShoppingList.addFromRecipe(this, recipe, portions);
        if (added == 0) {
            Toast.makeText(this, R.string.shopping_nothing_missing, Toast.LENGTH_SHORT).show();
            return;
        }

        updateShoppingButton();
        String message = getResources().getQuantityString(R.plurals.shopping_added_toast, added, added);
        Snackbar.make(findViewById(R.id.main), message, Snackbar.LENGTH_LONG)
                .setAnchorView(R.id.actionBar)
                .setAction(R.string.shopping_view_list, v -> openShoppingList())
                .show();
    }

    private void openShoppingList() {
        Intent intent = new Intent(this, ShoppingListActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(intent);
    }

    private void updateShoppingButton() {
        Button button = findViewById(R.id.buttonShoppingList);
        boolean inList = ShoppingList.containsRecipe(recipe);
        button.setText(inList ? R.string.shopping_added : R.string.shopping_add);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The list may have changed in another screen while this one was in the background.
        if (recipe != null) updateShoppingButton();
    }

    public void decreasePortions(View view) {
        if (portions <= MIN_PORTIONS) return;
        portions--;
        updatePortions();
        saveState();
    }

    public void increasePortions(View view) {
        if (portions >= maxPortions()) return;
        portions++;
        updatePortions();
        saveState();
    }

    private void updatePortions() {
        TextView portionsCount = findViewById(R.id.portionsCount);
        portionsCount.setText(String.valueOf(portions));

        TextView portionsLabel = findViewById(R.id.portionsLabel);
        portionsLabel.setText(capitalize(recipe.getServingName(portions)));

        findViewById(R.id.buttonLessPortions).setEnabled(portions > MIN_PORTIONS);
        findViewById(R.id.buttonMorePortions).setEnabled(portions < maxPortions());

        renderIngredients();
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) return getString(R.string.portions_label);
        return text.substring(0, 1).toUpperCase(Locale.getDefault()) + text.substring(1);
    }

    private void bindRecipe() {
        TextView category = findViewById(R.id.recipeCategory);
        category.setText(getString(R.string.recipe_overline, recipe.getCategory(), recipe.getRegion()));

        TextView title = findViewById(R.id.recipeTitle);
        title.setText(recipe.getName());

        TextView description = findViewById(R.id.recipeDescription);
        description.setText(recipe.getDescription());

        TextView time = findViewById(R.id.infoTimeValue);
        time.setText(RecipeFormat.time(this, recipe.getMinutes()));

        TextView difficulty = findViewById(R.id.infoDifficultyValue);
        difficulty.setText(recipe.getDifficulty());

        TextView calories = findViewById(R.id.infoCaloriesValue);
        calories.setText(recipe.getCalories());

        ImageView hero = findViewById(R.id.heroImage);

        if (recipe.hasImage()) {
            hero.setContentDescription(recipe.getName());
            ImageDownloader.load(hero, recipe.getImageUrl());
        } else {
            hero.setContentDescription(null);
            hero.setScaleType(ImageView.ScaleType.CENTER);
            hero.setImageResource(R.drawable.ic_photo_placeholder);
        }
        updateFavoriteButton();
        updateCookingButton();

        TextView credit = findViewById(R.id.photoCredit);
        if (recipe.getPhotoCredit() != null) {
            credit.setText(recipe.getPhotoCredit());
        } else {
            credit.setVisibility(View.GONE);
        }
    }

    private void renderIngredients() {
        LinearLayout container = findViewById(R.id.ingredientsContainer);
        container.removeAllViews();

        for (Ingredient ingredient : recipe.getIngredients()) {
            CheckBox checkBox = new CheckBox(this);
            checkBox.setText(RecipeFormat.ingredient(this, ingredient, portions, recipe.getServings()));
            checkBox.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            checkBox.setMinHeight(getResources().getDimensionPixelSize(R.dimen.row_min_height));
            checkBox.setButtonTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.herb)));
            checkBox.setChecked(ingredient.isChecked());
            applyCheckedStyle(checkBox, ingredient.isChecked());
            checkBox.setOnCheckedChangeListener((button, isChecked) -> {
                ingredient.setChecked(isChecked);
                applyCheckedStyle(checkBox, isChecked);
                saveState();
            });
            container.addView(checkBox);
        }
    }

    // Saves what the user left in this recipe: portions, checked ingredients and whether it was cooked.
    private void saveState() {
        // Null when the screen is closing because it was restored without user data.
        if (recipe == null) return;
        List<Integer> checked = new ArrayList<>();
        List<Ingredient> ingredients = recipe.getIngredients();
        for (int i = 0; i < ingredients.size(); i++) {
            if (ingredients.get(i).isChecked()) checked.add(i);
        }
        UserData.saveState(recipe.getId(), portions, checked, isCooked);
    }

    // The stored values come from the cloud: out of range values are ignored instead of trusted.
    private void restoreState() {
        isFavorite = UserData.isFavorite(recipe.getId());
        // The recipe in the intent is only a copy: the stored state decides which ingredients are checked.
        List<Ingredient> ingredients = recipe.getIngredients();
        for (Ingredient ingredient : ingredients) ingredient.setChecked(false);

        UserData.RecipeState state = UserData.getState(recipe.getId());
        if (state == null) return;
        if (state.portions >= MIN_PORTIONS && state.portions <= maxPortions()) portions = state.portions;
        for (int index : state.checked) {
            if (index >= 0 && index < ingredients.size()) ingredients.get(index).setChecked(true);
        }
        isCooked = state.cooked;
    }

    private void applyCheckedStyle(CheckBox checkBox, boolean isChecked) {
        int flags = checkBox.getPaintFlags();
        if (isChecked) {
            checkBox.setPaintFlags(flags | Paint.STRIKE_THRU_TEXT_FLAG);
            checkBox.setTextColor(ContextCompat.getColor(this, R.color.muted));
        } else {
            checkBox.setPaintFlags(flags & ~Paint.STRIKE_THRU_TEXT_FLAG);
            checkBox.setTextColor(ContextCompat.getColor(this, R.color.ink));
        }
    }

    private void renderSteps() {
        LinearLayout container = findViewById(R.id.stepsContainer);
        List<Step> steps = recipe.getSteps();
        int padding = getResources().getDimensionPixelSize(R.dimen.card_padding);
        int numberSize = getResources().getDimensionPixelSize(R.dimen.step_number_size);
        int gap = getResources().getDimensionPixelSize(R.dimen.step_gap);

        for (int i = 0; i < steps.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(padding, padding, padding, padding);

            TextView number = new TextView(this);
            number.setText(String.valueOf(i + 1));
            number.setGravity(Gravity.CENTER);
            number.setTypeface(Typeface.DEFAULT_BOLD);
            number.setTextColor(ContextCompat.getColor(this, R.color.herb_dark));
            number.setBackgroundResource(R.drawable.bg_step_number);
            row.addView(number, new LinearLayout.LayoutParams(numberSize, numberSize));

            TextView text = new TextView(this);
            text.setText(steps.get(i).getText());
            text.setTextColor(ContextCompat.getColor(this, R.color.ink));
            text.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1
            );
            textParams.setMarginStart(gap);
            row.addView(text, textParams);

            container.addView(row);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(STATE_RECIPE, recipe);
        outState.putInt(STATE_PORTIONS, portions);
        outState.putBoolean(STATE_FAVORITE, isFavorite);
        outState.putBoolean(STATE_COOKED, isCooked);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!UserData.isLoaded()) {
            MainActivity.openHome(this);
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_recipe_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        recipe = (Recipe) getIntent().getSerializableExtra(EXTRA_RECIPE);
        if (recipe == null) {
            finish();
            return;
        }
        portions = recipe.getServings();
        if (savedInstanceState == null) {
            restoreState();
        } else {
            // This copy keeps the ingredients the user had already checked.
            recipe = (Recipe) savedInstanceState.getSerializable(STATE_RECIPE);
            portions = savedInstanceState.getInt(STATE_PORTIONS);
            isFavorite = savedInstanceState.getBoolean(STATE_FAVORITE);
            isCooked = savedInstanceState.getBoolean(STATE_COOKED);
        }

        bindRecipe();
        updatePortions();
        renderSteps();
    }
}
