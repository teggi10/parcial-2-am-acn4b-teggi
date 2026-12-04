package ar.edu.davinci.fogon;

import android.util.Log;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The data of the signed in user: an in-memory copy that every screen reads, backed by Firestore.
 *
 * users/{uid}                 favorites, shopping and the state of each recipe detail
 * users/{uid}/recipes/{id}    the recipes the user created
 *
 * Nothing is written until everything has been loaded, otherwise an empty copy could overwrite the cloud data.
 * Writes are not awaited: Firestore keeps them and sends them when the connection is back.
 */
public class UserData {
    public interface Listener {
        void onUserDataLoaded();

        void onUserDataError();
    }

    /** What the user left in a recipe detail. The values come from the cloud, so check them before using them. */
    public static class RecipeState {
        public final int portions;
        public final List<Integer> checked;
        public final boolean cooked;

        public RecipeState(int portions, List<Integer> checked, boolean cooked) {
            this.portions = portions;
            this.checked = checked;
            this.cooked = cooked;
        }
    }

    private static final String TAG = "user-data";
    private static final String USERS = "users";
    private static final String RECIPES = "recipes";
    private static final String FAVORITES = "favorites";
    private static final String SHOPPING = "shopping";
    private static final String RECIPE_STATE = "recipeState";
    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {
    }.getType();

    private static final Gson gson = new Gson();
    private static final Set<Integer> favorites = new HashSet<>();
    private static final Map<Integer, RecipeState> states = new HashMap<>();

    // Whose data is in memory. Results that arrive for another user, or after a logout, are ignored.
    private static String ownerUid = null;
    private static int generation = 0;
    private static boolean documentLoaded = false;
    private static boolean recipesLoaded = false;
    private static boolean loading = false;
    private static int pending = 0;
    private static Listener listener = null;
    private static int lastCustomId = 0;

    private static String currentUid() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null ? null : user.getUid();
    }

    public static boolean isLoaded() {
        String uid = currentUid();
        return uid != null && uid.equals(ownerUid) && documentLoaded && recipesLoaded;
    }

    /**
     * Loads what is missing and tells the listener when it finishes. Calling it again, for example after a
     * rotation, replaces the listener without starting a second load.
     */
    public static void load(Listener newListener) {
        String uid = currentUid();
        if (uid == null) return;
        if (!uid.equals(ownerUid)) clear();
        ownerUid = uid;

        if (isLoaded()) {
            newListener.onUserDataLoaded();
            return;
        }
        listener = newListener;
        if (loading) return;
        loading = true;

        int currentGeneration = generation;
        DocumentReference document = userDocument(uid);
        if (!documentLoaded) {
            pending++;
            document.get().addOnCompleteListener(task -> onDocument(currentGeneration, uid, task));
        }
        if (!recipesLoaded) {
            pending++;
            document.collection(RECIPES).get().addOnCompleteListener(task -> onRecipes(currentGeneration, uid, task));
        }
    }

    /** The screen is going away: stop notifying it. The load itself keeps going. */
    public static void detach(Listener oldListener) {
        if (listener == oldListener) listener = null;
    }

    /** Forgets everything about the user. Called on logout. */
    public static void clear() {
        generation++;
        ownerUid = null;
        documentLoaded = false;
        recipesLoaded = false;
        loading = false;
        pending = 0;
        listener = null;
        lastCustomId = 0;
        favorites.clear();
        states.clear();
        ShoppingList.setItems(new ArrayList<>());
        RecipeRepository.setCustomRecipes(new ArrayList<>());
    }

    private static boolean isStale(int expectedGeneration, String uid) {
        return expectedGeneration != generation || !uid.equals(currentUid());
    }

    private static void onDocument(int expectedGeneration, String uid, Task<DocumentSnapshot> task) {
        if (isStale(expectedGeneration, uid)) return;
        if (task.isSuccessful()) {
            try {
                readDocument(task.getResult());
                documentLoaded = true;
            } catch (RuntimeException e) {
                logFailure("read user document", e);
            }
        } else {
            logFailure("load user document", task.getException());
        }
        finishOne();
    }

    private static void onRecipes(int expectedGeneration, String uid, Task<QuerySnapshot> task) {
        if (isStale(expectedGeneration, uid)) return;
        if (task.isSuccessful()) {
            try {
                readRecipes(task.getResult());
                recipesLoaded = true;
            } catch (RuntimeException e) {
                logFailure("read recipes", e);
            }
        } else {
            logFailure("load recipes", task.getException());
        }
        finishOne();
    }

    private static void finishOne() {
        pending--;
        if (pending > 0) return;
        loading = false;
        Listener target = listener;
        listener = null;
        if (target == null) return;
        if (isLoaded()) {
            target.onUserDataLoaded();
        } else {
            target.onUserDataError();
        }
    }

    private static void readDocument(DocumentSnapshot snapshot) {
        favorites.clear();
        states.clear();
        List<ShoppingItem> items = new ArrayList<>();

        if (snapshot.exists()) {
            Object storedFavorites = snapshot.get(FAVORITES);
            if (storedFavorites instanceof List) {
                for (Object id : (List<?>) storedFavorites) {
                    if (id instanceof Number) favorites.add(((Number) id).intValue());
                }
            }

            Object storedShopping = snapshot.get(SHOPPING);
            if (storedShopping instanceof List) {
                for (Object entry : (List<?>) storedShopping) {
                    ShoppingItem item = itemFromMap(entry);
                    if (item != null) items.add(item);
                }
            }

            Object storedStates = snapshot.get(RECIPE_STATE);
            if (storedStates instanceof Map) {
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) storedStates).entrySet()) {
                    readState(entry.getKey(), entry.getValue());
                }
            }
        }
        ShoppingList.setItems(items);
    }

    private static ShoppingItem itemFromMap(Object entry) {
        if (!(entry instanceof Map)) return null;
        Map<?, ?> map = (Map<?, ?>) entry;
        Object text = map.get("text");
        if (!(text instanceof String)) return null;
        Object recipeId = map.get("recipeId");
        Object recipeName = map.get("recipeName");

        ShoppingItem item = new ShoppingItem(
                (String) text,
                recipeId instanceof Number ? ((Number) recipeId).intValue() : ShoppingList.NO_RECIPE,
                recipeName instanceof String ? (String) recipeName : null
        );
        item.setChecked(Boolean.TRUE.equals(map.get("checked")));
        return item;
    }

    private static void readState(Object key, Object value) {
        if (!(key instanceof String) || !(value instanceof Map)) return;
        Map<?, ?> map = (Map<?, ?>) value;
        try {
            int recipeId = Integer.parseInt((String) key);
            if (!(map.get("portions") instanceof Number)) return;
            List<Integer> checked = new ArrayList<>();
            if (map.get("checked") instanceof List) {
                for (Object index : (List<?>) map.get("checked")) {
                    if (index instanceof Number) checked.add(((Number) index).intValue());
                }
            }
            states.put(recipeId, new RecipeState(
                    ((Number) map.get("portions")).intValue(), checked, Boolean.TRUE.equals(map.get("cooked"))
            ));
        } catch (NumberFormatException e) {
            // Not a recipe id: ignore the entry.
        }
    }

    private static void readRecipes(QuerySnapshot snapshot) {
        List<Recipe> recipes = new ArrayList<>();
        int highest = 0;
        for (QueryDocumentSnapshot document : snapshot) {
            try {
                Recipe recipe = gson.fromJson(gson.toJson(document.getData()), Recipe.class);
                if (recipe == null) continue;
                recipe.setId(Integer.parseInt(document.getId()));
                if (!recipe.isComplete()) continue;
                recipes.add(recipe);
                highest = Math.max(highest, recipe.getId());
            } catch (RuntimeException e) {
                // A recipe that cannot be read is skipped, the others still load.
                Log.e(TAG, "Skipped a stored recipe: " + e.getClass().getSimpleName());
            }
        }
        // Newest first: the ids grow with time.
        Collections.sort(recipes, (a, b) -> Integer.compare(b.getId(), a.getId()));
        RecipeRepository.setCustomRecipes(recipes);
        lastCustomId = Math.max(lastCustomId, highest);
    }

    // ---- Favorites ----

    public static boolean isFavorite(int recipeId) {
        return favorites.contains(recipeId);
    }

    public static void setFavorite(int recipeId, boolean favorite) {
        if (favorite) {
            favorites.add(recipeId);
        } else {
            favorites.remove(recipeId);
        }
        Object change = favorite ? FieldValue.arrayUnion(recipeId) : FieldValue.arrayRemove(recipeId);
        write(Collections.singletonMap(FAVORITES, change));
    }

    // ---- Recipe detail state ----

    /** Null when the user never changed anything in that recipe. */
    public static RecipeState getState(int recipeId) {
        return states.get(recipeId);
    }

    public static void saveState(int recipeId, int portions, List<Integer> checked, boolean cooked) {
        states.put(recipeId, new RecipeState(portions, new ArrayList<>(checked), cooked));

        Map<String, Object> state = new HashMap<>();
        state.put("portions", portions);
        state.put("checked", new ArrayList<>(checked));
        state.put("cooked", cooked);
        // Nested maps with merge: only this recipe is touched, the others keep their state.
        write(Collections.singletonMap(RECIPE_STATE, Collections.singletonMap(String.valueOf(recipeId), state)));
    }

    // ---- Shopping ----

    public static void saveShopping() {
        List<Map<String, Object>> stored = new ArrayList<>();
        for (ShoppingItem item : ShoppingList.getItems()) {
            Map<String, Object> map = new HashMap<>();
            map.put("text", item.getText());
            map.put("recipeId", item.getRecipeId());
            map.put("recipeName", item.getRecipeName());
            map.put("checked", item.isChecked());
            stored.add(map);
        }
        write(Collections.singletonMap(SHOPPING, stored));
    }

    // ---- Custom recipes ----

    /** Seconds since the epoch, so ids never collide with the ones from other sessions. */
    public static int newCustomId() {
        int id = (int) (System.currentTimeMillis() / 1000);
        if (id <= lastCustomId) id = lastCustomId + 1;
        while (RecipeRepository.containsId(id)) id++;
        lastCustomId = id;
        return id;
    }

    public static void saveRecipe(Recipe recipe) {
        if (!isLoaded()) return;
        // Recipe has private fields without getters for all of them, so Gson does the conversion.
        Map<String, Object> data = gson.fromJson(gson.toJson(recipe), MAP_TYPE);
        userDocument(ownerUid).collection(RECIPES).document(String.valueOf(recipe.getId()))
                .set(data)
                .addOnFailureListener(e -> logFailure("save recipe", e));
    }

    // ---- Firestore helpers ----

    private static DocumentReference userDocument(String uid) {
        return FirebaseFirestore.getInstance().collection(USERS).document(uid);
    }

    private static void write(Map<String, Object> data) {
        if (!isLoaded()) return;
        userDocument(ownerUid).set(data, SetOptions.merge())
                .addOnFailureListener(e -> logFailure("save user data", e));
    }

    // Only the kind of failure: the messages could carry the user id or content.
    private static void logFailure(String action, Exception e) {
        Log.e(TAG, "Could not " + action + (e == null ? "" : ": " + e.getClass().getSimpleName()));
    }
}
