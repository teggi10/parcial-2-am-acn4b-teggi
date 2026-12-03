package ar.edu.davinci.fogon;

import java.util.ArrayList;
import java.util.List;

public class RecipesResponse {
    private List<Recipe> recipes = new ArrayList<>();

    public List<Recipe> getRecipes() {
        return recipes;
    }

    public void removeIncomplete() {
        List<Recipe> complete = new ArrayList<>();
        if (recipes != null) {
            for (Recipe recipe : recipes) {
                if (recipe != null && recipe.isComplete()) complete.add(recipe);
            }
        }
        recipes = complete;
    }
}
