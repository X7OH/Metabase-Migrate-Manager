package ec.com.sidesoft.metabasemigrate.manager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.apache.log4j.Logger;
import org.codehaus.jettison.json.JSONArray;
import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONObject;

import ec.com.sidesoft.metabasemigrate.manager.util.ConfigUtil;
import ec.com.sidesoft.metabasemigrate.manager.util.LoggerUtil;

public class MigrateMetabase2 {
	private static final Logger log = Logger.getLogger(MigrateMetabase2.class);
    static Properties props = ConfigUtil.getMetabseProperties();

    private static String apiKey;
    private static String url; 
    private static String ApiSessionUR;
    private static String ApiSessionUM;
    private static String endpoint;
    private static String ColleccionRootName;
    
    static {
        try {
            url = getUrl();
            ApiSessionUR= getApiSessionUser(getUsRootEmail(), getUsRootPassword());
            ApiSessionUM= getApiSessionUser(getUsMigrateEmail(), getUsMigratePassword());
            apiKey = getApiKeyUsRoot();
            endpoint = url + "/api/collection";
            ColleccionRootName = "Estandar";
        } catch (IOException | JSONException e) {
            log.error("Failed to initialize API key or URL", e);
        }
    }

    public static void main(String[] args) throws Exception {

    	LoggerUtil logutil = new LoggerUtil();
        logutil.initLogging();
        try {
          MigrateMetabase2 ma = new MigrateMetabase2();
          ma.initSyncMetabase();
        } catch (Exception e) {
            System.err.println("Error crítico al iniciar la aplicación: " + e.getMessage());
        }   
    }
    
    
    public void initSyncMetabase() throws Exception {
//        this.log.info(String.format("URMETABASE_API_KEY: %s", apiKey));
        this.log.info(String.format("METABASE_URL: %s", url));
        
        // Obtener y procesar gráficas por categoría
        String personalId = getPersonalCollectionId();
	    if (personalId == null) {
	        System.err.println("No se pudo obtener la colección personal");
	    }

	    JSONArray subcollections = getSubcollections(personalId);
	    
//	    try (CloseableHttpClient client = HttpClients.createDefault()) {
//            duplicateCardToCollection(60, 14, client);
//        }
	    JSONArray result= getSubcollections(personalId);
	    Map<String, List<String>> resultfor = parseSubcollections(result);
	    PrintColeccionsAndEstandar(resultfor);
	    
//	    migratePersonalCollectionsFromRootToUser();
//	    migrateFromEstandarInPersonalRoot();
//	    
	    
//	    Integer estandarId = getCollectionIdByName(ColleccionRootName);
//	    JSONArray personalCollections = getChildCollectionNames(Integer.parseInt(getPersonalCollectionId()));
//	    JSONArray estandarCollections = getChildCollectionNamesEstandar(estandarId);
//
//	    MigrateColeccionsToEstandarRecursively(personalCollections, estandarCollections, estandarId);

//	    return new JSONObject().put("subcollections", subcollections);
//	    return processSubcollections(subcollections);
        
	}
    
    public static Map<String, List<String>> parseSubcollections(JSONArray json) throws JSONException {
        Map<String, List<String>> result = new HashMap<>();

        for (int i = 0; i < json.length(); i++) {
            JSONObject subcollection = json.getJSONObject(i);
            String groupName = subcollection.optString("name", "SinNombre");
            JSONArray children = subcollection.optJSONArray("children");

            List<String> subnames = new ArrayList<>();
            if (children != null) {
                for (int j = 0; j < children.length(); j++) {
                    JSONObject child = children.getJSONObject(j);
                    subnames.add(child.optString("name", "SinNombre"));
                }
            }

            result.put(groupName, subnames);
        }

        return result;
    }
    

    public static Integer getCollectionIdByName(String collectionName) throws IOException, JSONException {
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-Metabase-Session", ApiSessionUR);

            try (CloseableHttpResponse response = client.execute(get)) {
                String result = EntityUtils.toString(response.getEntity());
                JSONArray collections = new JSONArray(result);

                for (int i = 0; i < collections.length(); i++) {
                    JSONObject collection = collections.getJSONObject(i);
                    if (collectionName.equalsIgnoreCase(collection.optString("name"))) {
                    	System.out.println("Id de estandar: "+collection.getInt("id"));
                        return collection.getInt("id");
                    }
                }
            }
        }
        return null;
    }
    
    public static JSONObject findCollectionByName(JSONArray collections, String name) throws JSONException {
        for (int i = 0; i < collections.length(); i++) {
            JSONObject item = collections.getJSONObject(i);
            if (item.optString("name").equalsIgnoreCase(name)) {
                return item;
            }
        }
        return null;
    }

    
    public static JSONObject findCollectionByNameInChildren(JSONObject parent, String name) throws JSONException {
        if (!parent.has("children")) return null;
        JSONArray children = parent.getJSONArray("children");

        for (int i = 0; i < children.length(); i++) {
            JSONObject item = children.getJSONObject(i);
            if (item.has("children") && name.equalsIgnoreCase(item.getString("name"))) {
                return item;
            }
        }
        return null;
    }

    

    // Verifica si una card con nombre dado existe en un JSONArray
    public static boolean containsCardWithName(JSONArray children, String cardName) throws IOException, JSONException  {
        for (int i = 0; i < children.length(); i++) {
            JSONObject item = children.getJSONObject(i);
            if ("card".equalsIgnoreCase(item.optString("type")) &&
                cardName.equalsIgnoreCase(item.optString("name"))) {
                return true;
            }
        }
        return false;
    }
    
    
    
//    public void MigrateColeccionsToEstandarRecursively(JSONArray personalCollections, JSONArray estandarCollections, int estandarId) throws IOException, JSONException {
//    	try (CloseableHttpClient client = HttpClients.createDefault()) {
//    		String indent=" ";
//            for (int i = 0; i < personalCollections.length(); i++) {
//                JSONObject personalItem = personalCollections.getJSONObject(i);
//
//                if (!personalItem.has("children")) continue;
//
//                String personalName = personalItem.getString("name");
//
//                // Verifica si existe en el nivel actual
//                JSONObject estandarItem = findCollectionByName(estandarCollections, personalName);
//                int collectionId;
//                JSONArray estandarChildren;
//
//                if (estandarItem == null) {
//                    collectionId = createCollection(personalName, estandarId, client);
//                    estandarItem = new JSONObject();
//                    estandarItem.put("id", collectionId);
//                    estandarItem.put("name", personalName);
//                    estandarChildren = new JSONArray();
//                    estandarItem.put("children", estandarChildren);
//                    estandarCollections.put(estandarItem);
//                    System.out.println(indent + "🟢 Creada colección: " + personalName);
//                } else {
//                    collectionId = estandarItem.getInt("id");
//                    estandarChildren = estandarItem.optJSONArray("children");
//                    if (estandarChildren == null) {
//                        estandarChildren = new JSONArray();
//                        estandarItem.put("children", estandarChildren);
//                    }
//                    System.out.println(indent + "🔄 Ya existe colección: " + personalName);
//                }
//
//                JSONArray personalChildren = personalItem.optJSONArray("children");
//                if (personalChildren != null && personalChildren.length() > 0) {
//
//                	for (int j = 0; j < personalChildren.length(); j++) {
//                        JSONObject child = personalChildren.getJSONObject(j);
//
//                        if (child.has("children")) {
//                            // Subcolección → recursivo
//                            MigrateColeccionsToEstandarRecursively(new JSONArray().put(child), estandarChildren, collectionId);
//                        } else {
//                            int itemId = child.getInt("id");
//                            String itemType = child.optString("type");
//                            String itemName = child.optString("name");
//
//                            // Verifica si ya existe (evita duplicar por nombre)
//                            if (!existsByName(estandarChildren, itemName)) {
//                                if ("card".equalsIgnoreCase(itemType)) {
//                                    duplicateCardToCollection(itemId, collectionId, client);
//                                } else if ("dashboard".equalsIgnoreCase(itemType)) {
////                                    duplicateDashboardToCollection(itemId, collectionId, client);
////                                	duplicateDashboardToCollection(itemId, collectionId, client, ApiSessionUM);
//                                	cloneDashboardCompletamente(itemId, collectionId, client);
//
//
//                                } else {
//                                    System.out.println(indent + "❌ Tipo no soportado: " + itemType + " (" + itemName + ")");
//                                }
//                            } else {
//                                System.out.println(indent + "⏩ Ya existe ítem: " + itemName);
//                            }
//                        }
//                    }
//                }
//            }
//        }
//    }

    public static boolean existsByName(JSONArray items, String name) throws JSONException {
        for (int i = 0; i < items.length(); i++) {
            JSONObject obj = items.getJSONObject(i);
            if (obj.optString("name").equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public static void duplicateDashboardToCollection(int sourceDashboardId, int targetCollectionId, CloseableHttpClient client, String sessionToken) throws IOException, JSONException {
        HttpGet get = new HttpGet(url + "/api/dashboard/" + sourceDashboardId);
        get.setHeader("X-Metabase-Session", sessionToken);

        JSONObject originalDashboard;
        try (CloseableHttpResponse response = client.execute(get)) {
            String json = EntityUtils.toString(response.getEntity());
            originalDashboard = new JSONObject(json);
        }

        // Eliminar campos que no se deben reenviar
        originalDashboard.remove("id");
        originalDashboard.remove("creator_id");
        originalDashboard.put("collection_id", targetCollectionId);
        originalDashboard.put("description", "Copia automática desde Java");

        // ⚠️ Limpieza de ordered_cards para evitar errores
        if (originalDashboard.has("ordered_cards")) {
            JSONArray cards = originalDashboard.getJSONArray("ordered_cards");
            JSONArray cleanedCards = new JSONArray();

            for (int i = 0; i < cards.length(); i++) {
                JSONObject card = cards.getJSONObject(i);

                // Verifica que tenga ID de card
                if (!card.has("card_id")) {
                    System.out.println("⛔ Card sin ID en dashboard, se omite.");
                    continue;
                }

                JSONObject cleaned = new JSONObject();
                cleaned.put("card_id", card.getInt("card_id"));
                cleaned.put("sizeX", card.optInt("sizeX", 2));
                cleaned.put("sizeY", card.optInt("sizeY", 2));
                cleaned.put("col", card.optInt("col", 0));
                cleaned.put("row", card.optInt("row", 0));
                cleanedCards.put(cleaned);
            }

            originalDashboard.put("ordered_cards", cleanedCards);
        }

        // Envío del POST para crear el dashboard duplicado
        HttpPost post = new HttpPost(url + "/api/dashboard");
        post.setHeader("X-Metabase-Session", sessionToken);
        post.setHeader("Content-Type", "application/json");
        post.setEntity(new StringEntity(originalDashboard.toString(), StandardCharsets.UTF_8));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            int statusCode = response.getStatusLine().getStatusCode();

            if (statusCode >= 400) {
                System.err.println("❌ Error copiando dashboard: " + result);
                return;
            }

            JSONObject jsonResponse = new JSONObject(result);
            System.out.println("✅ Dashboard duplicado: " + jsonResponse.getString("name") + " → ID nuevo: " + jsonResponse.getInt("id"));
        }
    }


    
    public void PrintColeccionsAndEstandar(Map<String, List<String>> PSubColecctionNames) throws IOException, JSONException {
        Integer estandarId = getCollectionIdByName(ColleccionRootName);
        if (estandarId == null) throw new RuntimeException("❌ No se encontró la colección 'Estandar'");

        // Obtener lista de nombres ya existentes bajo 'Estandar'
        JSONArray coleccionesYaCopiadas = getChildCollectionNamesEstandar(estandarId);
        System.out.println("Datos de Coleccion Estandar"+"\n"+coleccionesYaCopiadas.toString(2));
        
        JSONArray coleccionesUsuario2 = getChildCollectionNames(293,"d4d32f0c-b214-4ce5-bbb2-96190d5c7a78");
        System.out.println("Datos de Coleccion De Ventas de Usuario 2"+"\n");
        
        JSONArray estandarData = getCollectionItemsRecursively(303, ApiSessionUR, url);
        System.out.println("Datos de Colección Estandar:");
        System.out.println(estandarData.toString(2));

//        String PersonalId= getPersonalCollectionId();
//        JSONArray coleccionesPersonal = getChildCollectionNames(Integer.parseInt(PersonalId) );
//        System.out.println("Colecciones de Coleccion Personal sin Estandar"+"\n"+coleccionesPersonal.toString(2));

    }
    public JSONArray getCollectionItemsRecursively(int collectionId, String apiSession, String url) throws IOException, JSONException {
        String endpoint = url + "/api/collection/" + collectionId + "/items";
        JSONArray result = new JSONArray();

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-Metabase-Session", apiSession);

            try (CloseableHttpResponse response = client.execute(get)) {
                String responseString = EntityUtils.toString(response.getEntity());
                JSONObject jsonResponse = new JSONObject(responseString);
                JSONArray items = jsonResponse.getJSONArray("data");

                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    String model = item.optString("model");

                    if ("collection".equals(model)) {
                        int subCollectionId = item.getInt("id");
                        String collectionName = item.optString("name");

                        // Llamada recursiva para obtener los hijos
                        JSONArray children = getCollectionItemsRecursively(subCollectionId, apiSession, url);

                        JSONObject collection = new JSONObject();
                        collection.put("id", subCollectionId);
                        collection.put("name", collectionName);
                        collection.put("children", children);

                        result.put(collection);

                    } else if ("card".equals(model) || "dashboard".equals(model)) {
                        JSONObject cardOrDashboard = new JSONObject();
                        cardOrDashboard.put("id", item.getInt("id"));
                        cardOrDashboard.put("name", item.optString("name"));
                        cardOrDashboard.put("type", model);

                        result.put(cardOrDashboard);
                    }
                }
            }
        }

        return result;
    }

    public static JSONArray getChildCollectionNames(int parentId, String sessionToken) throws IOException, JSONException  {	
    	JSONArray children = new JSONArray();
        
        // Endpoint para obtener todos los items de la colección principal
        String endpoint = url + "/api/collection/" + parentId + "/items";

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-Metabase-Session", ApiSessionUR);

            try (CloseableHttpResponse response = client.execute(get)) {
                String result = EntityUtils.toString(response.getEntity());
                JSONObject jsonResponse = new JSONObject(result);
                JSONArray items = jsonResponse.getJSONArray("data");
                
                
                	for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.getJSONObject(i);
                        String model = item.optString("model");
                        
                        if ("collection".equals(model)) {
                            String collectionName = item.optString("name");
                            
                            // --- Lógica de filtrado correcta ---
                            // Si el nombre de la colección es "Estandar", la omitimos y pasamos al siguiente item
                            if (ColleccionRootName.equals(collectionName)) {
                                continue;
                            }
                            // --- Fin de la lógica de filtrado ---
                            
                            int collectionId = item.getInt("id");
                            
                            JSONObject collectionObj = new JSONObject();
                            collectionObj.put("id", collectionId);
                            collectionObj.put("name", collectionName);
                            
                            // Llamada recursiva para obtener hijos y gráficas de esta colección
                            JSONArray subItems = getChildCollectionNames(collectionId, sessionToken);
                            
                            if (subItems.length() > 0) {
                                collectionObj.put("children", subItems);
                            }
                            
                            children.put(collectionObj);
                            
                        } 
                        else {
                            int cardId = item.getInt("id");
                            String cardName = item.optString("name");
                            
                            JSONObject cardObj = new JSONObject();
                            cardObj.put("id", cardId);
                            cardObj.put("name", cardName);
                            cardObj.put("type", model);
                            
                            children.put(cardObj);
                        }
                    }
                }
            }
            return children;
        }
    
    public static JSONArray getChildCollectionNamesEstandar(int parentId) throws IOException, JSONException {
    	JSONArray children = new JSONArray();
        
        // Endpoint para obtener todos los items de la colección principal
        String endpoint = url + "/api/collection/" + parentId + "/items";

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-API-Key", apiKey);
            get.setHeader("X-Metabase-Session", ApiSessionUR);

            try (CloseableHttpResponse response = client.execute(get)) {
                String result = EntityUtils.toString(response.getEntity());
                JSONObject jsonResponse = new JSONObject(result);
                JSONArray items = jsonResponse.getJSONArray("data");

                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    String model = item.optString("model");
                    
                    if ("collection".equals(model)) {
                        int collectionId = item.getInt("id");
                        String collectionName = item.optString("name");
                        
                        if ("prb".equalsIgnoreCase(collectionName)) {
                        	continue;
                        }
                        JSONObject collectionObj = new JSONObject();
                        collectionObj.put("id", collectionId);
                        collectionObj.put("name", collectionName);

                    	// Llamada recursiva para obtener hijos y gráficas de esta colección
                        JSONArray subItems = getChildCollectionNamesEstandar(collectionId);
                        
                        if (subItems.length() > 0) {
                            collectionObj.put("children", subItems);
                        }
                        
                        children.put(collectionObj);
                        
                    } 
                    else {
                        int cardId = item.getInt("id");
                        String cardName = item.optString("name");
                        
                        // Crea un objeto JSON para la gráfica
                        JSONObject cardObj = new JSONObject();
                        cardObj.put("id", cardId);
                        cardObj.put("name", cardName);
                        cardObj.put("type", model); 
                        
                        children.put(cardObj);
                    }
                }
            }
        }
        return children;
    }
    
    public static Integer getPersonalCollectionIdByUserEmail(String email, String sessionToken) throws IOException, JSONException {
        String endpoint = url + "/api/user";

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-Metabase-Session", sessionToken);

            try (CloseableHttpResponse response = client.execute(get)) {
                String result = EntityUtils.toString(response.getEntity());
                JSONObject json = new JSONObject(result);
                JSONArray users = json.getJSONArray("data");

                for (int i = 0; i < users.length(); i++) {
                    JSONObject user = users.getJSONObject(i);
                    if (email.equalsIgnoreCase(user.optString("email"))) {
                    	System.out.println("ID de colección personal del usuario Root - Migrar: " + user.getInt("personal_collection_id"));
                        return user.getInt("personal_collection_id");
                    }
                }
            }
        }

        throw new IOException("No se encontró el usuario con email: " + email);
    }
    
    public void migratePersonalCollectionsFromRootToUser() throws Exception {
        String rootEmail = getUsRootEmail();
        String rootPassword = getUsRootPassword();
        String targetEmail = getUsMigrateEmail();
        String targetPassword = getUsMigratePassword();

        String sessionRoot = getApiSessionUser(rootEmail, rootPassword);
        String sessionTarget = getApiSessionUser(targetEmail, targetPassword);

        int rootCollectionId = getPersonalCollectionIdByUserEmail(rootEmail, sessionRoot);
        int targetCollectionId = getPersonalCollectionIdByUserEmail(targetEmail, sessionTarget);

        System.out.println("🔁 Migrando desde colección root ID=" + rootCollectionId + " a usuario ID=" + targetCollectionId);

        JSONArray personalCollections = getChildCollectionNames(rootCollectionId, sessionRoot);
        JSONArray targetCollections = getChildCollectionNames(targetCollectionId, sessionTarget);

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            migrateCollectionsRecursively(personalCollections, targetCollections, targetCollectionId, client, sessionRoot, sessionTarget);
        }
    }
    public static Integer findSubcollectionId(int parentId, String name, String sessionToken) throws IOException, JSONException {
        String endpoint = url + "/api/collection/" + parentId + "/items";

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-Metabase-Session", sessionToken);

            try (CloseableHttpResponse response = client.execute(get)) {
                String result = EntityUtils.toString(response.getEntity());
                JSONObject json = new JSONObject(result);
                JSONArray items = json.getJSONArray("data");

                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    if ("collection".equals(item.optString("model")) &&
                        name.equalsIgnoreCase(item.optString("name"))) {
                        return item.getInt("id");
                    }
                }
            }
        }

        return null;
    }
//    public static void cloneDashboardCompletamente(int dashboardIdOrigen, int collectionIdDestino, 
//    		CloseableHttpClient client, String sourceSession, String targetSession) throws IOException, JSONException {
//        // Paso 1: Obtener el dashboard original
//        HttpGet getDashboard = new HttpGet(url + "/api/dashboard/" + dashboardIdOrigen);
//        getDashboard.setHeader("X-API-Key", apiKey);
//        getDashboard.setHeader("X-Metabase-Session", ApiSessionUR);
//
//        JSONObject dashboardOriginal;
//        try (CloseableHttpResponse response = client.execute(getDashboard)) {
//            String json = EntityUtils.toString(response.getEntity());
//            dashboardOriginal = new JSONObject(json);
//        }
//
//        // Paso 2: Obtener tarjetas del dashboard
//        JSONArray orderedCards = dashboardOriginal.optJSONArray("ordered_cards");
//        JSONArray newOrderedCards = new JSONArray();
//
//        for (int i = 0; i < orderedCards.length(); i++) {
//            JSONObject cardData = orderedCards.getJSONObject(i);
//            JSONObject card = cardData.getJSONObject("card");
//            int originalCardId = card.getInt("id");
//
//            // Clonar la card y obtener nuevo ID
//            JSONObject newCard = cloneCard(originalCardId, collectionIdDestino, client);
//            int newCardId = newCard.getInt("id");
//
//            // Crear nueva entrada para ordered_cards
//            JSONObject newOrderedCard = new JSONObject();
//            newOrderedCard.put("card_id", newCardId);
//            newOrderedCard.put("sizeX", cardData.optInt("sizeX", 2));
//            newOrderedCard.put("sizeY", cardData.optInt("sizeY", 2));
//            newOrderedCard.put("row", cardData.optInt("row", 0));
//            newOrderedCard.put("col", cardData.optInt("col", 0));
//            newOrderedCards.put(newOrderedCard);
//        }
//
//        // Paso 3: Crear el nuevo dashboard
//        JSONObject newDashboard = new JSONObject();
//        newDashboard.put("name", dashboardOriginal.getString("name") + " - Copia");
//        newDashboard.put("description", "Copia automática desde Java");
//        newDashboard.put("collection_id", collectionIdDestino);
//        newDashboard.put("ordered_cards", newOrderedCards);
//
//        HttpPost post = new HttpPost(url + "/api/dashboard");
//        post.setHeader("X-API-Key", apiKey);
//        post.setHeader("X-Metabase-Session", ApiSessionUR);
//        post.setHeader("Content-Type", "application/json");
//        post.setEntity(new StringEntity(newDashboard.toString(), "UTF-8"));
//
//        try (CloseableHttpResponse response = client.execute(post)) {
//            String result = EntityUtils.toString(response.getEntity());
//            JSONObject resJson = new JSONObject(result);
//            System.out.println("✅ Dashboard clonado: " + resJson.getString("name") + " → ID nuevo: " + resJson.getInt("id"));
//        }
//    }
//    
    public static void cloneDashboardCompletamente(int dashboardIdOrigen, int collectionIdDestino, 
            CloseableHttpClient client, String sourceSession, String targetSession) throws IOException, JSONException {
        
        // 1. Obtener el dashboard original con todos sus detalles
        HttpGet getDashboard = new HttpGet(url + "/api/dashboard/" + dashboardIdOrigen);
        getDashboard.setHeader("X-Metabase-Session", sourceSession);

        JSONObject dashboardOriginal;
        try (CloseableHttpResponse response = client.execute(getDashboard)) {
            String json = EntityUtils.toString(response.getEntity());
            dashboardOriginal = new JSONObject(json);
        }

        // 2. Obtener las cards del dashboard con sus parámetros y mapeos
        JSONArray orderedCards = dashboardOriginal.optJSONArray("ordered_cards");
        JSONArray newOrderedCards = new JSONArray();

        // 3. Clonar cada card y mantener el mapeo de IDs original→nuevo
        Map<Integer, Integer> cardIdMapping = new HashMap<>();
        for (int i = 0; i < orderedCards.length(); i++) {
            JSONObject cardData = orderedCards.getJSONObject(i);
            if (!cardData.has("card_id")) continue;

            int originalCardId = cardData.getInt("card_id");
            JSONObject newCard = cloneCard(originalCardId, collectionIdDestino, client, sourceSession, targetSession);
            int newCardId = newCard.getInt("id");
            cardIdMapping.put(originalCardId, newCardId);

            // 4. Crear nueva entrada para ordered_cards con todos los detalles
            JSONObject newOrderedCard = new JSONObject();
            // Copiar todos los campos relevantes
            newOrderedCard.put("card_id", newCardId);
            newOrderedCard.put("sizeX", cardData.optInt("sizeX", 2));
            newOrderedCard.put("sizeY", cardData.optInt("sizeY", 2));
            newOrderedCard.put("row", cardData.optInt("row", 0));
            newOrderedCard.put("col", cardData.optInt("col", 0));
            
            // Copiar visualization_settings si existen
            if (cardData.has("visualization_settings")) {
                newOrderedCard.put("visualization_settings", cardData.getJSONObject("visualization_settings"));
            }

            // 5. Copiar y actualizar los parameter_mappings
            if (cardData.has("parameter_mappings")) {
                JSONArray originalMappings = cardData.getJSONArray("parameter_mappings");
                JSONArray newMappings = new JSONArray();
                
                for (int j = 0; j < originalMappings.length(); j++) {
                    JSONObject mapping = originalMappings.getJSONObject(j);
                    JSONObject newMapping = new JSONObject(mapping.toString());
                    newMapping.put("card_id", newCardId);
                    newMappings.put(newMapping);
                }
                
                newOrderedCard.put("parameter_mappings", newMappings);
            }

            newOrderedCards.put(newOrderedCard);
        }

        // 6. Crear el nuevo dashboard con todos los parámetros y configuraciones
        JSONObject newDashboard = new JSONObject();
        // Campos básicos
        newDashboard.put("name", dashboardOriginal.getString("name") + " - Copia");
        newDashboard.put("description", "Copia exacta desde Java - " + new java.util.Date());
        newDashboard.put("collection_id", collectionIdDestino);
        
        // Copiar parámetros del dashboard
        if (dashboardOriginal.has("parameters")) {
            newDashboard.put("parameters", dashboardOriginal.getJSONArray("parameters"));
        }
        
        // Configuraciones adicionales
        newDashboard.put("width", dashboardOriginal.optString("width", "fixed"));
        newDashboard.put("auto_apply_filters", dashboardOriginal.optBoolean("auto_apply_filters", true));
        
        // Añadir las cards clonadas
        newDashboard.put("ordered_cards", newOrderedCards);

        // 7. Enviar la solicitud para crear el nuevo dashboard
        HttpPost post = new HttpPost(url + "/api/dashboard");
        post.setHeader("X-Metabase-Session", targetSession);
        post.setHeader("Content-Type", "application/json");
        post.setEntity(new StringEntity(newDashboard.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            if (response.getStatusLine().getStatusCode() != 200) {
                throw new IOException("Error al crear dashboard: " + result);
            }
            
            JSONObject resJson = new JSONObject(result);
            System.out.println("✅ Dashboard clonado exactamente: " + resJson.getString("name") + 
                             " → ID nuevo: " + resJson.getInt("id"));
            
            // Opcional: Actualizar las cards con los nuevos dashboard_id si es necesario
            updateCardsWithNewDashboardId(cardIdMapping.values(), resJson.getInt("id"), client, targetSession);
        }
    }

    // Método auxiliar para clonar cards
    private static JSONObject cloneCard(int cardId, int newCollectionId, 
            CloseableHttpClient client, String sourceSession, String targetSession) throws IOException, JSONException {
        
        // Obtener card original
        HttpGet getCard = new HttpGet(url + "/api/card/" + cardId);
        getCard.setHeader("X-Metabase-Session", sourceSession);

        JSONObject originalCard;
        try (CloseableHttpResponse response = client.execute(getCard)) {
            String json = EntityUtils.toString(response.getEntity());
            originalCard = new JSONObject(json);
        }

        // Preparar nueva card
        originalCard.put("collection_id", newCollectionId);
        originalCard.put("description", "Card clonada para dashboard - " + new java.util.Date());
        
        // Crear nueva card
        HttpPost post = new HttpPost(url + "/api/card");
        post.setHeader("X-Metabase-Session", targetSession);
        post.setHeader("Content-Type", "application/json");
        post.setEntity(new StringEntity(originalCard.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            return new JSONObject(result);
        }
    }

    // Método auxiliar para actualizar cards con el nuevo dashboard_id (opcional)
    private static void updateCardsWithNewDashboardId(Collection<Integer> cardIds, int dashboardId, 
            CloseableHttpClient client, String session) {
        // Implementación opcional si necesitas actualizar las cards con el nuevo dashboard_id
    }
    
    private static void duplicatePulseToCollection(int pulseId, int collectionId, 
    	    CloseableHttpClient client, String sourceSession, String targetSession) throws IOException, JSONException {
    	    
    	    // 1. Obtener el pulse original
    	    String getUrl = url + "/api/pulse/" + pulseId;
    	    HttpGet getRequest = new HttpGet(getUrl);
    	    getRequest.setHeader("X-Metabase-Session", sourceSession);
    	    
    	    try (CloseableHttpResponse response = client.execute(getRequest)) {
    	        String responseBody = EntityUtils.toString(response.getEntity());
    	        JSONObject pulseJson = new JSONObject(responseBody);
    	        
    	        // 2. Preparar el nuevo pulse
    	        pulseJson.remove("id");
    	        pulseJson.put("collection_id", collectionId);
    	        pulseJson.put("name", pulseJson.getString("name") + " (Copia)");
    	        
    	        // 3. Crear el nuevo pulse
    	        String postUrl = url + "/api/pulse";
    	        HttpPost postRequest = new HttpPost(postUrl);
    	        postRequest.setHeader("X-Metabase-Session", targetSession);
    	        postRequest.setHeader("Content-Type", "application/json");
    	        postRequest.setEntity(new StringEntity(pulseJson.toString()));
    	        
    	        try (CloseableHttpResponse postResponse = client.execute(postRequest)) {
    	            if (postResponse.getStatusLine().getStatusCode() != 200) {
    	                throw new IOException("Error al clonar pulse: " + 
    	                    EntityUtils.toString(postResponse.getEntity()));
    	            }
    	        }
    	    }
    	}


    public static JSONObject cloneCard(int cardId, int newCollectionId, CloseableHttpClient client) throws IOException, JSONException {
        HttpGet getCard = new HttpGet(url + "/api/card/" + cardId);
        getCard.setHeader("X-API-Key", apiKey);
        getCard.setHeader("X-Metabase-Session", ApiSessionUR);

        JSONObject originalCard;
        try (CloseableHttpResponse response = client.execute(getCard)) {
            String json = EntityUtils.toString(response.getEntity());
            originalCard = new JSONObject(json);
        }

        // Actualiza la colección y descripción
        originalCard.put("collection_id", newCollectionId);
        originalCard.put("description", "Card clonada para dashboard");

        HttpPost post = new HttpPost(url + "/api/card");
        post.setHeader("X-API-Key", apiKey);
        post.setHeader("X-Metabase-Session", ApiSessionUR);
        post.setHeader("Content-Type", "application/json");
        post.setEntity(new StringEntity(originalCard.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            return new JSONObject(result);
        }
    }

    
    public void migrateFromEstandarInPersonalRoot() throws Exception {
        String rootEmail = getUsRootEmail();
        String rootPassword = getUsRootPassword();
        String targetEmail = getUsMigrateEmail();
        String targetPassword = getUsMigratePassword();

        String sessionRoot = getApiSessionUser(rootEmail, rootPassword);
        String sessionTarget = getApiSessionUser(targetEmail, targetPassword);

        int rootPersonalId = getPersonalCollectionIdByUserEmail(rootEmail, sessionRoot);
        int targetPersonalId = getPersonalCollectionIdByUserEmail(targetEmail, sessionTarget);

        Integer estandarId = findSubcollectionId(rootPersonalId, ColleccionRootName, sessionRoot);
        
        
        if (estandarId == null) {
            throw new RuntimeException("❌ No se encontró la subcolección 'Estandar' en la colección personal del root.");
        }

        System.out.println("📂 Copiando desde colección Estandar ID=" + estandarId + " → colección personal usuario migrado ID=" + targetPersonalId);

        JSONArray estandarCollections = getChildCollectionNames(estandarId, sessionRoot);
        JSONArray targetCollections = getChildCollectionNames(targetPersonalId, sessionTarget);

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            migrateCollectionsRecursively(estandarCollections, targetCollections, targetPersonalId, client, sessionRoot, sessionTarget);
        }
    }

    
//    public static void migrateCollectionsRecursively(
//    	    JSONArray sourceItems, JSONArray targetItems,
//    	    int targetParentId, CloseableHttpClient client,
//    	    String sessionSource, String sessionTarget
//    	) throws IOException, JSONException {
//
//    	    for (int i = 0; i < sourceItems.length(); i++) {
//    	        JSONObject item = sourceItems.getJSONObject(i);
//    	        String name = item.getString("name");
//
//    	        boolean exists = existsByName(targetItems, name);
//    	        int newCollectionId = -1;
//
//    	        if (item.has("children")) {
//    	            if (!exists) {
//    	                newCollectionId = createCollectionWithSession(name, targetParentId, client, sessionTarget);
//    	                System.out.println("📁 Copiando colección: " + name);
//    	            } else {
//    	                System.out.println("⏭️ Ya existe colección: " + name);
//    	                continue;
//    	            }
//
//    	            JSONArray children = item.getJSONArray("children");
//    	            migrateCollectionsRecursively(children, new JSONArray(), newCollectionId, client, sessionSource, sessionTarget);
//    	        } else {
//    	            String type = item.optString("type");
//    	            int id = item.getInt("id");
////		            if (type.isEmpty()) {
////		                System.out.println("⚠️ Tipo no especificado para: " + name);
////		                continue;
////		            }
//    	            if (!exists) {
//    	                switch (type.toLowerCase()) {
//    	                    case "card":
//    	                        duplicateCardToCollectionWithSessions(id, targetParentId, client, sessionSource, sessionTarget);
//    	                        System.out.println("🃏 Copiada card: " + name);
//    	                        break;
////    	                    case "dashboard":
//////    	                        cloneDashboardCompletamente(id, targetParentId, client, sessionSource, sessionTarget);
//////    	                        System.out.println("📊 Copiado dashboard: " + name);
////    	                        break;
//    	                    case "pulse":
//    	                        duplicatePulseToCollection(id, targetParentId, client, sessionSource, sessionTarget);
//    	                        System.out.println("📡 Copiado pulse: " + name);
//    	                        break;
//    	                    // Agrega más casos según los tipos que necesites soportar
//    	                    default:
//    	                        System.out.println("⚠️ Tipo no soportado: " + type + " (" + name + ")");
//    	                }
//
//    	            } else {
//    	                System.out.println("⏭️ Ya existe ítem: " + name);
//    	            }
//    	        }
//    	    }
//    	}
    
    public static void migrateCollectionsRecursively(
    	    JSONArray sourceItems, JSONArray targetItems,
    	    int targetParentId, CloseableHttpClient client,
    	    String sessionSource, String sessionTarget
    	) throws IOException, JSONException {

    	    for (int i = 0; i < sourceItems.length(); i++) {
    	        JSONObject item = sourceItems.getJSONObject(i);
    	        String name = item.getString("name");

    	        if (item.has("children")) {
    	            // Manejo de colecciones
    	            JSONObject targetCollection = findCollectionByName(targetItems, name);
    	            int newCollectionId;
    	            
    	            if (targetCollection == null) {
    	                // Colección no existe - crearla
    	                newCollectionId = createCollectionWithSession(name, targetParentId, client, sessionTarget);
    	                System.out.println("📁 Creando colección: " + name);
    	                targetCollection = new JSONObject();
    	                targetCollection.put("id", newCollectionId);
    	                targetCollection.put("name", name);
    	                targetCollection.put("children", new JSONArray());
    	                targetItems.put(targetCollection);
    	            } else {
    	                // Colección existe - obtener su ID
    	                newCollectionId = targetCollection.getInt("id");
    	                System.out.println("↩️ Colección existente: " + name + " (ID: " + newCollectionId + ")");
    	            }

    	            // Procesar hijos recursivamente
    	            JSONArray sourceChildren = item.getJSONArray("children");
    	            JSONArray targetChildren = targetCollection.optJSONArray("children");
    	            if (targetChildren == null) {
    	                targetChildren = new JSONArray();
    	                targetCollection.put("children", targetChildren);
    	            }
    	            
    	            migrateCollectionsRecursively(sourceChildren, targetChildren, newCollectionId, client, sessionSource, sessionTarget);
    	        } 
    	        else {
    	            // Manejo de elementos individuales
    	            String type = item.optString("type", "").toLowerCase();
    	            int id = item.getInt("id");

    	            // Verificar si existe en la colección actual
    	            boolean exists = existsByName(targetItems, name);
    	            
    	            if (!exists) {
    	                try {
    	                    switch (type) {
    	                        case "card":
    	                            duplicateCardToCollectionWithSessions(id, targetParentId, client, sessionSource, sessionTarget);
    	                            System.out.println("✅ Card copiada: " + name);
    	                            break;
    	                        case "dashboard":
    	                            cloneDashboardCompletamente(id, targetParentId, client, sessionSource, sessionTarget);
    	                            System.out.println("📊 Dashboard copiado: " + name);
    	                            break;
    	                        case "pulse":
    	                            duplicatePulseToCollection(id, targetParentId, client, sessionSource, sessionTarget);
    	                            System.out.println("📡 Pulse copiado: " + name);
    	                            break;
    	                        case "dataset":
    	                            // Opción 1: Tratar como card
    	                            duplicateCardToCollectionWithSessions(id, targetParentId, client, sessionSource, sessionTarget);
    	                            System.out.println("📊 Dataset tratado como card: " + name);
    	                            // Opción 2: Omitir con mensaje
    	                            // System.out.println("⚠️ Dataset omitido: " + name);
    	                            break;
    	                        default:
    	                            System.out.println("⚠️ Tipo no soportado (" + type + "): " + name);
    	                            continue; // Saltar este elemento pero continuar con los demás
    	                    }
    	                    
    	                    // Si llegamos aquí, el elemento fue copiado exitosamente
    	                    // Podemos agregarlo a targetItems si es necesario
    	                    JSONObject newItem = new JSONObject();
    	                    newItem.put("id", id);
    	                    newItem.put("name", name);
    	                    newItem.put("type", type);
    	                    targetItems.put(newItem);
    	                    
    	                } catch (Exception e) {
    	                    System.err.println("❌ Error al copiar " + type + " '" + name + "': " + e.getMessage());
    	                    // Continuar con el siguiente elemento a pesar del error
    	                    continue;
    	                }
    	            } else {
    	                System.out.println("⏩ Elemento existente: " + name);
    	            }
    	        }
    	    }
    	}
//    public static void migrateCollectionsRecursively(
//    	    JSONArray sourceItems, JSONArray targetItems,
//    	    int targetParentId, CloseableHttpClient client,
//    	    String sessionSource, String sessionTarget
//    	) throws IOException, JSONException {
//
//    	    for (int i = 0; i < sourceItems.length(); i++) {
//    	        JSONObject item = sourceItems.getJSONObject(i);
//    	        String name = item.getString("name");
//
//    	        boolean exists = existsByName(targetItems, name);
//    	        int newCollectionId = -1;
//
//    	        if (item.has("children")) {
//    	            if (!exists) {
//    	                newCollectionId = createCollectionWithSession(name, targetParentId, client, sessionTarget);
//    	                System.out.println("📁 Copiando colección: " + name);
//    	            } else {
//    	                System.out.println("⏭️ Ya existe colección: " + name);
//    	                continue;
//    	            }
//
//    	            JSONArray children = item.getJSONArray("children");
//    	            migrateCollectionsRecursively(children, new JSONArray(), newCollectionId, client, sessionSource, sessionTarget);
//    	        } else {
//    	            String type = item.optString("type");
//    	            int id = item.getInt("id");
//
//    	            if (!exists) {
//    	                if ("card".equalsIgnoreCase(type)) {
//    	                    duplicateCardToCollectionWithSessions(id, targetParentId, client, sessionSource, sessionTarget);
//    	                } else {
//    	                    System.out.println("⚠️ Tipo no soportado: " + type);
//    	                }
//    	            } else {
//    	                System.out.println("⏭️ Ya existe ítem: " + name);
//    	            }
//    	        }
//    	    }
//    	}

    public static int createCollectionWithSession(String name, int parentId, CloseableHttpClient client, String sessionToken) throws IOException, JSONException {
        String endpoint = url + "/api/collection";
        HttpPost post = new HttpPost(endpoint);
        post.setHeader("Content-Type", "application/json");
        post.setHeader("X-Metabase-Session", sessionToken);

        JSONObject body = new JSONObject();
        body.put("name", name);
        body.put("parent_id", parentId);
        body.put("description", "Copiado automáticamente desde Java");

        post.setEntity(new StringEntity(body.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject json = new JSONObject(result);
            return json.getInt("id");
        }
    }
    
    public static void duplicateCardToCollectionWithSessions(int sourceCardId, int targetCollectionId, CloseableHttpClient client, String sessionSource, String sessionTarget) throws IOException, JSONException {
        // Obtener la card desde la sesión del root
        HttpGet get = new HttpGet(url + "/api/card/" + sourceCardId);
        get.setHeader("X-Metabase-Session", sessionSource);

        JSONObject originalCard;
        try (CloseableHttpResponse response = client.execute(get)) {
            String json = EntityUtils.toString(response.getEntity());
            originalCard = new JSONObject(json);
        }

        // Modificar y reenviar con sesión destino
        originalCard.put("collection_id", targetCollectionId);
        originalCard.put("description", "Copia automática");

        HttpPost post = new HttpPost(url + "/api/card");
        post.setHeader("Content-Type", "application/json");
        post.setHeader("X-Metabase-Session", sessionTarget);
        post.setEntity(new StringEntity(originalCard.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject resJson = new JSONObject(result);
            System.out.println("✅ Card duplicada: " + resJson.getString("name") + " → ID nuevo: " + resJson.getInt("id"));
        }
    }

    public static int createCollection(String name, int parentId, CloseableHttpClient client) throws IOException, JSONException {
        String endpoint = url + "/api/collection";
        HttpPost post = new HttpPost(endpoint);
        post.setHeader("X-API-Key", apiKey);
        post.setHeader("Content-Type", "application/json");
        post.setHeader("X-Metabase-Session", ApiSessionUR);

        JSONObject body = new JSONObject();
        body.put("name", name);
        body.put("parent_id", parentId);
        body.put("description", "Copiado automáticamente");
        post.setEntity(new StringEntity(body.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject json = new JSONObject(result);
            System.out.println("✅ Colección creada: " + name + " (ID: " + json.getInt("id") + ")");
            return json.getInt("id");
        }
    }

    public static void duplicateCardToCollection(int sourceCardId, int targetCollectionId, CloseableHttpClient client) throws IOException, JSONException {
        // Paso 1: Obtener la definición original
        HttpGet get = new HttpGet(url + "/api/card/" + sourceCardId);
        get.setHeader("X-API-Key", apiKey);
        get.setHeader("X-Metabase-Session", ApiSessionUR);

        JSONObject originalCard;
        try (CloseableHttpResponse response = client.execute(get)) {
            String json = EntityUtils.toString(response.getEntity());
            originalCard = new JSONObject(json);
        }

        // Paso 2: Modificar descripción y colección destino
        originalCard.put("collection_id", targetCollectionId);
        originalCard.put("description", "Copia automática realizada desde Java");

        // Paso 3: Enviar POST para crear la copia
        HttpPost post = new HttpPost(url + "/api/card");
        post.setHeader("X-API-Key", apiKey);
        post.setHeader("X-Metabase-Session", ApiSessionUR);
        post.setHeader("Content-Type", "application/json");
        post.setEntity(new StringEntity(originalCard.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject resJson = new JSONObject(result);
            System.out.println("✅ Card duplicada: " + resJson.getString("name") + " → ID nuevo: " + resJson.getInt("id"));
        }
    }

    public static boolean collectionExists(String collectionName, int parentId) throws IOException, JSONException {
        String endpoint = url + "/api/collection/" + parentId;
        
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-API-Key", apiKey);
            get.setHeader("X-Metabase-Session", ApiSessionUR);

            try (CloseableHttpResponse response = client.execute(get)) {
                String result = EntityUtils.toString(response.getEntity());
                JSONObject collectionData = new JSONObject(result);
                JSONArray children = collectionData.optJSONArray("children");

                if (children != null) {
                    for (int i = 0; i < children.length(); i++) {
                        JSONObject child = children.getJSONObject(i);
                        String existingName = child.optString("name");
                        if (existingName.equalsIgnoreCase(collectionName)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
    

    
    public static String getPersonalCollectionId() throws IOException, JSONException {

	    try (CloseableHttpClient client = HttpClients.createDefault()) {
	        HttpGet get = new HttpGet(endpoint);
	        get.setHeader("X-API-Key", apiKey);

	        try (CloseableHttpResponse response = client.execute(get)) {
	            String json = EntityUtils.toString(response.getEntity());
	            JSONArray collections = new JSONArray(json);

	            for (int i = 0; i < collections.length(); i++) {
	                JSONObject collection = collections.getJSONObject(i);
	                String name = collection.optString("name");
	                // Aquí el filtro debe coincidir con el nombre EXACTO o parcial, según tu caso
	                if (name != null && (name.equalsIgnoreCase("Personal") || name.toLowerCase().contains("personal"))) {
	                    String id = collection.optString("id");
	                    System.out.println("🧩 ID de colección 'Personal': " + id);

	                    return id;
	                }
	            }
	        }
	    }

	    System.out.println("No se encontró la colección 'Personal'");
	    return null;
	}
    
    public static JSONArray getSubcollections(String personalCollectionId) throws IOException, JSONException {

	    String endpoint = url + "/api/collection/tree";

	    try (CloseableHttpClient client = HttpClients.createDefault()) {
	        HttpGet get = new HttpGet(endpoint);
	        get.setHeader("X-API-Key", apiKey);

	        try (CloseableHttpResponse response = client.execute(get)) {
	            String json = EntityUtils.toString(response.getEntity());
	            JSONArray tree = new JSONArray(json);

	            // Buscar la colección con id == personalCollectionId
	            for (int i = 0; i < tree.length(); i++) {
	                JSONObject collection = tree.getJSONObject(i);
	                String id = collection.optString("id");
	                if (id.equals(personalCollectionId)) {
	                    // Retornar el arreglo 'children' o arreglo vacío si no existe
	                	
	                    return collection.has("children") ? collection.getJSONArray("children") : new JSONArray();
	                }
	            }
	        }catch (Exception e) {
			}
	    }
	    System.out.println("No se encontró la colección personal en el árbol");
	    return new JSONArray();
	}
	
	
    public static String genUUID() {
	    return java.util.UUID.randomUUID().toString().replace("-", "").toUpperCase();
	  }

    // Métodos existentes que se mantienen igual
    public static String getApiKeyUsRoot() throws IOException{
		String apiKey = props.containsKey("URMETABASE_API_KEY") ? props.getProperty("URMETABASE_API_KEY") : "N/A";
		return apiKey;
	}
    
    public static String getApiKeyUsMigrate() throws IOException{
		String apiKey = props.containsKey("UMMETABASE_API_KEY") ? props.getProperty("URMETABASE_API_KEY") : "N/A";
		return apiKey;
	}
    
	
	
	public static String getUsRootEmail() throws IOException{
		String apiKey = props.containsKey("METABASE_USROOT") ? props.getProperty("METABASE_USROOT") : "N/A";
		return apiKey;
	}
	public static String getUsRootPassword() throws IOException{
		String apiKey = props.containsKey("METABASE_USROOTPASS") ? props.getProperty("METABASE_USROOTPASS") : "N/A";
		return apiKey;
	}
	public static String getUsMigrateEmail() throws IOException{
		String apiKey = props.containsKey("METABASE_USMIGRATE") ? props.getProperty("METABASE_USMIGRATE") : "N/A";
		return apiKey;
	}
	public static String getUsMigratePassword() throws IOException{
		String apiKey = props.containsKey("METABASE_USMIGRATEPASS") ? props.getProperty("METABASE_USMIGRATEPASS") : "N/A";
		return apiKey;
	}
	
	public static String getUrl() throws IOException {
		String url = props.getProperty("METABASE_URL");
		return url;
	}
//	public static String getApiSessionUsRoot() throws IOException {
//		String endpoint= url + "/api/session"; 
//		try (CloseableHttpClient client = HttpClients.createDefault()) {
//	    	HttpGet get = new HttpGet(endpoint);
//			get.setHeader("X-API-Key", apiKey);
//			String ApiSession;
//			try (CloseableHttpResponse response = client.execute(get)){
//				HttpEntity ent= response.getEntity();
//				if (ent!=null) {
//					return EntityUtils.toString(ent);
//				} else {
//					throw new IOException("Respuesta vacía del servidor");
//				}
//			}
//			
//		}		
//	}
	public static String getApiSessionUser(String useremail, String userpassword) throws IOException, JSONException{
		String credentials= useremail+ ":" + userpassword ;
	    String encodedCreds = Base64.getEncoder().encodeToString(credentials.getBytes());	    
	    String endpoint = url + "/api/session";
	 // Cuerpo de la petición en JSON
	    JSONObject body = new JSONObject();
	    body.put("username", useremail);
	    body.put("password", userpassword);
	    HttpPost post = new HttpPost(endpoint);
	    post.setHeader("Content-Type", "application/json");
	    post.setEntity(new StringEntity(body.toString(), StandardCharsets.UTF_8));
	    try (CloseableHttpClient client = HttpClients.createDefault();
	            CloseableHttpResponse response = client.execute(post)) {
	           HttpEntity entity = response.getEntity();
	           if (entity != null) {
	               String result = EntityUtils.toString(entity).trim();
	               JSONObject jsonResponse = new JSONObject(result);
	               return jsonResponse.getString("id").toString();
	           }
	       }
	       return null;
	   }
	
//	public static String getApiSessionUsMigrate() throws IOException {
//		String endpoint= url + "/api/session"; 
//		try (CloseableHttpClient client = HttpClients.createDefault()) {
//	    	HttpGet get = new HttpGet(endpoint);
//			get.setHeader("X-API-Key", apiKey);
//			String ApiSession;
//			try (CloseableHttpResponse response = client.execute(get)){
//				HttpEntity ent= response.getEntity();
//				if (ent!=null) {
//					return EntityUtils.toString(ent);
//				} else {
//					throw new IOException("Respuesta vacía del servidor");
//				}
//			}
//			
//		}		
//	}
	
	public static String getId() throws IOException {
		String idDashboard = props.getProperty("DASHBOARD_ID");
		return idDashboard;
	}
}
