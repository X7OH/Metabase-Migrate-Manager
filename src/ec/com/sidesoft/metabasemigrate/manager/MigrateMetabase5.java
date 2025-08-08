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
import org.apache.http.client.methods.HttpPut;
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

public class MigrateMetabase5 {
	private static final Logger log = Logger.getLogger(MigrateMetabase5.class);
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
          MigrateMetabase5 ma = new MigrateMetabase5();
          ma.initSyncMetabase();
        } catch (Exception e) {
            System.err.println("Error crítico al iniciar la aplicación: " + e.getMessage());
        }   
    }
    
    
    public void initSyncMetabase() throws Exception {
//        this.log.info(String.format("URMETABASE_API_KEY: %s", apiKey));
        this.log.info(String.format("METABASE_URL: %s", url));
        
        // Obtener y procesar gráficas por categoría
//        String personalId = getPersonalCollectionId();
//	    if (personalId == null) {
//	        System.err.println("No se pudo obtener la colección personal");
//	    }
//
//	    JSONArray subcollections = getSubcollections(personalId);
	    
//	    JSONArray result= getSubcollections(personalId);
//	    Map<String, List<String>> resultfor = parseSubcollections(result);
//	    PrintColeccionsAndEstandar(resultfor);
	    
	    migrateFromEstandarInPersonalRoot();

        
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


    
    public static boolean existsByName(JSONArray items, String name) throws JSONException {
        for (int i = 0; i < items.length(); i++) {
            JSONObject obj = items.getJSONObject(i);
            if (obj.optString("name").equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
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
                            if ("Estandar".equals(collectionName)) {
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
            throw new RuntimeException("❌ No se encontró la subcolección 'Estandar'");
        }

        JSONArray estandarCollections = getChildCollectionNames(estandarId, sessionRoot);

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            migrateCollectionsRecursively(estandarCollections, targetPersonalId, "/Estandar", 
                                        client, sessionRoot, sessionTarget);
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

    

	public void migrateCollectionsRecursively(JSONArray sourceCollections, int targetParentId, String currentPath,
	        CloseableHttpClient client, String sessionSource, String sessionTarget) throws IOException, JSONException {
	    
	    for (int i = 0; i < sourceCollections.length(); i++) {
	        JSONObject sourceCollection = sourceCollections.getJSONObject(i);
	        migrateCollectionsRecursively(sourceCollection, targetParentId, currentPath, 
	                                    client, sessionSource, sessionTarget);
	    }
	}

    
	public void migrateCollectionsRecursively(JSONObject sourceCollection, int targetParentId, String currentPath,
	        CloseableHttpClient client, String sessionSource, String sessionTarget) throws IOException, JSONException {
	    
	    String name = sourceCollection.getString("name");
	    int sourceId = sourceCollection.getInt("id");
	    String newPath = currentPath + "/" + name;

	    // Buscar colección existente considerando la ruta completa
	    Integer existingTargetId = getCollectionIdByNameAndPath(name, targetParentId, newPath, client, sessionTarget);

	    int targetCollectionId;
	    if (existingTargetId == null) {
	        targetCollectionId = createCollection(name, targetParentId, newPath, client, sessionTarget);
	        System.out.println("✅ Colección creada: " + name + " (Ruta: " + newPath + ")");
	    } else {
	        targetCollectionId = existingTargetId;
	        System.out.println("🔄 Ya existe colección: " + name + " (Ruta: " + newPath + ")");
	    }

	    // Copiar items (cards/dashboards) si no existen
	    JSONArray sourceItems = getItemsFromCollection(sourceId, client, sessionSource);
	    JSONArray targetItems = getItemsFromCollection(targetCollectionId, client, sessionTarget);

	    for (int i = 0; i < sourceItems.length(); i++) {
	        JSONObject item = sourceItems.getJSONObject(i);
	        String itemName = item.getString("name");
	        String type = item.getString("model");
	        int itemId = item.getInt("id");

	        // Verificar existencia considerando el parentId
	        boolean exists = existsInTarget(itemName, type, targetCollectionId, targetItems);

	        if (!exists) {
	            switch (type) {
	                case "card":
	                case "dataset":
	                    duplicateCardToCollectionWithSessions(itemId, targetCollectionId, client, sessionSource, sessionTarget);
	                    break;
	                case "dashboard":
	                    cloneDashboardCompletamente(itemId, targetCollectionId, client, sessionSource, sessionTarget);
	                    break;
	                default:
	                    System.out.println("⚠️ Tipo no soportado: " + type);
	            }
	        } else {
	            System.out.println("⏭️ Ya existe ítem: " + itemName + " en " + newPath);
	        }
	    }

	    // Migrar subcolecciones recursivamente
	    JSONArray subcollections = getSubcollections(sourceId, client, sessionSource);
	    for (int i = 0; i < subcollections.length(); i++) {
	        JSONObject subcollection = subcollections.getJSONObject(i);
	        migrateCollectionsRecursively(subcollection, targetCollectionId, newPath, 
	                                    client, sessionSource, sessionTarget);
	    }
	}

    
    public Integer getCollectionIdByNameAndPath(String name, int parentId, String path, 
    		CloseableHttpClient client, String session) throws IOException, JSONException {
        JSONArray children = getSubcollections(parentId, client, session);
        for (int i = 0; i < children.length(); i++) {
            JSONObject child = children.getJSONObject(i);
            if (child.getString("name").equalsIgnoreCase(name)) {
            	String description = child.optString("description", "");
            	if (description.contains(path)) {
                    return child.getInt("id");
                }
                
            }
        }
        return null;
    }
    
    public boolean existsInTarget(String name, String type, JSONArray targetItems) throws JSONException {
        for (int i = 0; i < targetItems.length(); i++) {
            JSONObject item = targetItems.getJSONObject(i);
            if (item.getString("name").equalsIgnoreCase(name) && item.getString("model").equalsIgnoreCase(type)) {
                return true;
            }
        }
        return false;
    }

    public static void cloneDashboardToCollection(int dashboardId, int targetCollectionId, CloseableHttpClient client, String sessionSource, String sessionTarget) throws IOException, JSONException {
        // Obtener dashboard original
        HttpGet get = new HttpGet(url + "/api/dashboard/" + dashboardId);
        get.setHeader("X-Metabase-Session", sessionSource);

        JSONObject originalDashboard;
        try (CloseableHttpResponse response = client.execute(get)) {
            String json = EntityUtils.toString(response.getEntity());
            originalDashboard = new JSONObject(json);
        }

        // Modificar colección destino y limpiar IDs o campos únicos que causen error
        originalDashboard.put("collection_id", targetCollectionId);
        originalDashboard.remove("id"); // para evitar conflicto en la creación
        originalDashboard.put("description", "Copia automática");

        // Crear dashboard copiado en destino
        HttpPost post = new HttpPost(url + "/api/dashboard");
        post.setHeader("Content-Type", "application/json");
        post.setHeader("X-Metabase-Session", sessionTarget);
        post.setEntity(new StringEntity(originalDashboard.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject resJson = new JSONObject(result);
            System.out.println("✅ Dashboard duplicado: " + resJson.getString("name") + " → ID nuevo: " + resJson.getInt("id"));
        }
    }

    
    public static void cloneDashboardCompletamente(int dashboardIdOrigen, int collectionIdDestino,
            CloseableHttpClient client, String sourceSession, String targetSession) throws IOException, JSONException {

        // 1. Obtener el dashboard original con todos sus detalles
        HttpGet getDashboard = new HttpGet(url + "/api/dashboard/" + dashboardIdOrigen);
        getDashboard.setHeader("X-Metabase-Session", sourceSession);
        
        System.out.println("Dashboard ID a clonar: " + dashboardIdOrigen + " → Nueva colección ID: " + collectionIdDestino);
        
        JSONObject dashboardOriginal;
        try (CloseableHttpResponse response = client.execute(getDashboard)) {
            String json = EntityUtils.toString(response.getEntity());
            dashboardOriginal = new JSONObject(json);
//            System.out.println("✅ Dashboard original obtenido: " + dashboardOriginal.toString(2));
        }

        // 2. Obtener las dashcards del dashboard con sus parámetros y mapeos
        JSONArray dashcards = dashboardOriginal.optJSONArray("dashcards");
        JSONArray newDashcards = new JSONArray();
        
//        System.out.println("Dashcards a clonar: " + dashcards.toString(2));

        // 3. Clonar cada card y mantener el mapeo de IDs original→nuevo
        Map<Integer, Integer> cardIdMapping = new HashMap<>();

        for (int i = 0; i < dashcards.length(); i++) {
            JSONObject dashcard = dashcards.getJSONObject(i);
            if (!dashcard.has("card_id")) continue;

            int originalCardId = dashcard.getInt("card_id");

            // Clonar la card, devuelve el JSON con la nueva card creada (incluye nuevo "id")
            JSONObject newCard = cloneCard(originalCardId, collectionIdDestino, client, sourceSession, targetSession);

            if (newCard == null || !newCard.has("id")) {
                System.err.println("❌ No se pudo clonar la card ID " + originalCardId);
                continue;
            }

            int newCardId = newCard.getInt("id");
            cardIdMapping.put(originalCardId, newCardId);

            // 4. Crear nuevo dashcard con los campos copiados y actualizado card_id
            JSONObject newDashcard = new JSONObject();

            newDashcard.put("size_x", dashcard.optInt("size_x", 2));
            newDashcard.put("size_y", dashcard.optInt("size_y", 2));
            newDashcard.put("row", dashcard.optInt("row", 0));
            newDashcard.put("col", dashcard.optInt("col", 0));
            newDashcard.put("dashboard_tab_id", dashcard.opt("dashboard_tab_id")); // puede ser null
            newDashcard.put("card_id", newCardId);

            if (dashcard.has("visualization_settings")) {
                newDashcard.put("visualization_settings", dashcard.getJSONObject("visualization_settings"));
            }

            if (dashcard.has("parameter_mappings")) {
                JSONArray originalMappings = dashcard.getJSONArray("parameter_mappings");
                JSONArray newMappings = new JSONArray();
                for (int j = 0; j < originalMappings.length(); j++) {
                    JSONObject mapping = originalMappings.getJSONObject(j);
                    JSONObject newMapping = new JSONObject(mapping.toString());
                    newMapping.put("card_id", newCardId);
                    newMappings.put(newMapping);
                }
                newDashcard.put("parameter_mappings", newMappings);
            }

            newDashcards.put(newDashcard);
        }
//
        // 5. Crear el nuevo dashboard con todos los parámetros y configuraciones
        JSONObject newDashboard = new JSONObject();

        newDashboard.put("name", dashboardOriginal.getString("name") + " - Copia");
        newDashboard.put("description", "Copia exacta desde Java - " + new java.util.Date());
        newDashboard.put("collection_id", collectionIdDestino);

        if (dashboardOriginal.has("parameters")) {
            newDashboard.put("parameters", dashboardOriginal.getJSONArray("parameters"));
        }

        newDashboard.put("width", dashboardOriginal.optString("width", "fixed"));
        newDashboard.put("auto_apply_filters", dashboardOriginal.optBoolean("auto_apply_filters", true));

        // Añadir las dashcards clonadas
        newDashboard.put("dashcards", newDashcards);

        // 6. Enviar la solicitud para crear el nuevo dashboard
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

            // Opcional: actualizar cards si tu versión lo requiere
            updateCardsWithNewDashboardId(cardIdMapping.values(), resJson.getInt("id"), client, targetSession);
        }
    }

    
//    public static JSONObject cloneCard(int cardId, int targetCollectionId, CloseableHttpClient client,
//            String sessionSource, String sessionTarget) throws IOException, JSONException {
//		// Obtener detalles de la card desde el origen
//		String getUrl = url + "/api/card/" + cardId;
//		HttpGet getRequest = new HttpGet(getUrl);
//		getRequest.setHeader("X-Metabase-Session", sessionSource);
//		
//		try (CloseableHttpResponse response = client.execute(getRequest)) {
//			String json = EntityUtils.toString(response.getEntity());
//			JSONObject card = new JSONObject(json);
//			
//			// Quitar campos que no pueden ser enviados al crear una nueva card
//			card.remove("id");
//			card.remove("creator");
//			card.remove("updated_at");
//			card.remove("created_at");
//			card.remove("embedding_params");
//			card.remove("cache_ttl");
//			card.remove("collection_position");
//			card.remove("last-edit-info"); // campo de solo lectura
//			card.remove("database_id"); // opcional, depende si quieres mantenerla
//			
//			// Cambiar nombre si deseas diferenciarla
//			String originalName = card.getString("name");
//			card.put("name", originalName + " - Copia");
//			
//			// Asignar la colección destino
//			card.put("collection_id", targetCollectionId);
//			
//			// Crear la nueva card en la colección destino
//			String postUrl = url + "/api/card";
//			HttpPost postRequest = new HttpPost(postUrl);
//			postRequest.setHeader("Content-Type", "application/json");
//			postRequest.setHeader("X-Metabase-Session", sessionTarget);
//			postRequest.setEntity(new StringEntity(card.toString(), StandardCharsets.UTF_8));
//			
//			try (CloseableHttpResponse postResponse = client.execute(postRequest)) {
//				int status = postResponse.getStatusLine().getStatusCode();
//				String responseBody = EntityUtils.toString(postResponse.getEntity());
//				
//				if (status == 200 || status == 201) {
//					System.out.println("✅ Card clonada correctamente: " + originalName);
//				} else {
//					System.err.println("❌ Error al clonar card (" + cardId + "): " + responseBody);
//					return new JSONObject(responseBody); // dentro del bloque POST
//				}
//			}
//		}
//		return null;
//		
//    }	
    public static JSONObject cloneCard(int cardId, int targetCollectionId, CloseableHttpClient client, String sessionSource, String sessionTarget) throws IOException, JSONException {
        // 1. Obtener la card original
        String getEndpoint = url + "/api/card/" + cardId;
        HttpGet get = new HttpGet(getEndpoint);
        get.setHeader("X-Metabase-Session", sessionSource);

        JSONObject cardData;
        try (CloseableHttpResponse response = client.execute(get)) {
            String result = EntityUtils.toString(response.getEntity());
            cardData = new JSONObject(result);
        }

        // 2. Preparar el nuevo JSON para clonar la card
        JSONObject newCard = new JSONObject();
        newCard.put("name", cardData.getString("name") + " - Copia");
        newCard.put("description", cardData.optString("description", ""));
        newCard.put("display", cardData.getString("display"));
        newCard.put("dataset_query", cardData.getJSONObject("dataset_query"));
        newCard.put("visualization_settings", cardData.getJSONObject("visualization_settings"));
        newCard.put("collection_id", targetCollectionId);

        if (cardData.has("parameter_mappings")) {
            newCard.put("parameter_mappings", cardData.getJSONArray("parameter_mappings"));
        }

        // 3. Crear la nueva card
        HttpPost post = new HttpPost(url + "/api/card");
        post.setHeader("X-Metabase-Session", sessionTarget);
        post.setHeader("Content-Type", "application/json");
        post.setEntity(new StringEntity(newCard.toString(), StandardCharsets.UTF_8));

        try (CloseableHttpResponse response = client.execute(post)) {
            String responseText = EntityUtils.toString(response.getEntity());
            int statusCode = response.getStatusLine().getStatusCode();

            if (statusCode != 200) {
                System.err.println("❌ Error al clonar card. Código: " + statusCode + ", Respuesta: " + responseText);
                return null;
            }

            JSONObject createdCard = new JSONObject(responseText);
            System.out.println("🟢 Card clonada con ID: " + createdCard.getInt("id"));
            return createdCard;
        }
    }


    public static void updateCardsWithNewDashboardId(Collection<Integer> newCardIds, int newDashboardId, 
            CloseableHttpClient client, String session) throws IOException, JSONException {
        
        for (Integer cardId : newCardIds) {
            // Obtener los detalles actuales de la card
            HttpGet get = new HttpGet(url + "/api/card/" + cardId);
            get.setHeader("X-Metabase-Session", session);
            
            JSONObject cardData;
            try (CloseableHttpResponse response = client.execute(get)) {
                String json = EntityUtils.toString(response.getEntity());
                cardData = new JSONObject(json);
            }

            // ⚠️ Esta parte depende de si tu implementación personalizada requiere asignar un dashboard_id explícito
            // Normalmente las cards no llevan un dashboard_id, pero si tú lo necesitas, se puede hacer así:
            // Agregar el dashboard_id al JSON solo si tiene sentido para tu versión

            // En este ejemplo vamos a hacer una edición parcial de los datos (aunque Metabase usualmente no requiere esto)

            JSONObject updatePayload = new JSONObject();
            updatePayload.put("name", cardData.getString("name"));
            updatePayload.put("description", cardData.optString("description", ""));
            updatePayload.put("dataset_query", cardData.getJSONObject("dataset_query"));
            updatePayload.put("visualization_settings", cardData.getJSONObject("visualization_settings"));
            updatePayload.put("collection_id", cardData.optInt("collection_id", 0));
            updatePayload.put("display", cardData.optString("display", "table"));
            updatePayload.put("archived", cardData.optBoolean("archived", false));
            updatePayload.put("collection_position", cardData.opt("collection_position"));
            updatePayload.put("parameter_mappings", cardData.optJSONArray("parameter_mappings"));

            // 🔧 Si tu versión de Metabase permite asociar card directamente a un dashboard:
            // updatePayload.put("dashboard_id", newDashboardId); // solo si aplica

            // Enviar la actualización
            HttpPut put = new HttpPut(url + "/api/card/" + cardId);
            put.setHeader("X-Metabase-Session", session);
            put.setHeader("Content-Type", "application/json");
            put.setEntity(new StringEntity(updatePayload.toString(), "UTF-8"));

            try (CloseableHttpResponse response = client.execute(put)) {
                String result = EntityUtils.toString(response.getEntity());
                int status = response.getStatusLine().getStatusCode();
                if (status != 200) {
                    System.err.println("⚠️ Error al actualizar card ID " + cardId + ": " + result);
                } else {
                    System.out.println("🛠️ Card actualizada correctamente: ID " + cardId);
                }
            }
        }
    }


//    public static int createCollection(String name, int parentId, CloseableHttpClient client, String session) throws IOException, JSONException {
    public static int createCollection(String name, int parentId, String originalPath, CloseableHttpClient client, String session) throws IOException, JSONException {
    	String endpoint = url + "/api/collection";
        HttpPost post = new HttpPost(endpoint);
        post.setHeader("X-Metabase-Session", session);
        post.setHeader("Content-Type", "application/json");

        JSONObject body = new JSONObject();
        body.put("name", name);
        body.put("parent_id", parentId);
        body.put("description", "Copiado automáticamente desde: " + originalPath);

        post.setEntity(new StringEntity(body.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(post)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject json = new JSONObject(result);
            System.out.println("✅ Colección creada: " + name + " (ID: " + json.getInt("id") + ")");
            return json.getInt("id");
        }
    }
    
    public static JSONArray getItemsFromCollection(int collectionId, CloseableHttpClient client, String session) throws IOException, JSONException {
        String endpoint = url + "/api/collection/" + collectionId + "/items";
        HttpGet get = new HttpGet(endpoint);
        get.setHeader("X-Metabase-Session", session);

        try (CloseableHttpResponse response = client.execute(get)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject jsonResponse = new JSONObject(result);
            return jsonResponse.getJSONArray("data");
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
    
//    Metodos de validacion de Duplicacion de elementos
    public boolean existsInTarget(String name, String type, int parentId, JSONArray targetItems) throws JSONException {
        for (int i = 0; i < targetItems.length(); i++) {
            JSONObject item = targetItems.getJSONObject(i);
            if (item.getString("name").equalsIgnoreCase(name) && 
                item.getString("model").equalsIgnoreCase(type) &&
                item.optInt("collection_id", -1) == parentId) {
                return true;
            }
        }
        return false;
    }
    
//    public static JSONArray getSubcollections(String personalCollectionId) throws IOException, JSONException {
//
//	    String endpoint = url + "/api/collection/tree";
//
//	    try (CloseableHttpClient client = HttpClients.createDefault()) {
//	        HttpGet get = new HttpGet(endpoint);
//	        get.setHeader("X-API-Key", apiKey);
//
//	        try (CloseableHttpResponse response = client.execute(get)) {
//	            String json = EntityUtils.toString(response.getEntity());
//	            JSONArray tree = new JSONArray(json);
//
//	            // Buscar la colección con id == personalCollectionId
//	            for (int i = 0; i < tree.length(); i++) {
//	                JSONObject collection = tree.getJSONObject(i);
//	                String id = collection.optString("id");
//	                if (id.equals(personalCollectionId)) {
//	                    // Retornar el arreglo 'children' o arreglo vacío si no existe
//	                	
//	                    return collection.has("children") ? collection.getJSONArray("children") : new JSONArray();
//	                }
//	            }
//	        }catch (Exception e) {
//			}
//	    }
//	    System.out.println("No se encontró la colección personal en el árbol");
//	    return new JSONArray();
//	}
    public static JSONArray getSubcollections(int collectionId, CloseableHttpClient client, String session) throws IOException, JSONException {
        String endpoint = url + "/api/collection/" + collectionId + "/items";
        HttpGet get = new HttpGet(endpoint);
        get.setHeader("X-Metabase-Session", session);

        try (CloseableHttpResponse response = client.execute(get)) {
            String result = EntityUtils.toString(response.getEntity());
            JSONObject jsonResponse = new JSONObject(result);
            JSONArray items = jsonResponse.getJSONArray("data");
            JSONArray collections = new JSONArray();

            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                if ("collection".equals(item.optString("model"))) {
                    collections.put(item);
                }
            }
            return collections;
        }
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
	
	public static String getId() throws IOException {
		String idDashboard = props.getProperty("DASHBOARD_ID");
		return idDashboard;
	}
}
