package ec.com.sidesoft.metabasemigrate.manager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpDelete;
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

public class MigrateMetabase {
	private static final Logger log = Logger.getLogger(MigrateMetabase.class);
    static Properties props = ConfigUtil.getMetabseProperties();

    private static String apiKey;
    private static String url; 
    private static String ApiSessionUR;
    private static String ApiSessionUM;
    private static String endpoint;
    private static String ColleccionRootName;
    private static List<String> databaseProps = new ArrayList<>();
    private static String dbServer;
    private static String dbName;
    private static String dbuser;
    private static String dbPass;
    private static String dbPort;
    private static Integer newDbId;
    private Map<Integer, Integer> collectionIdMap = new HashMap<>();
    private Map<Integer, Integer> cardIdMapping = new HashMap<>();


    
    public MigrateMetabase() throws IOException, JSONException {
        init();
    }
    
    private void init() throws IOException, JSONException {
            this.url = getUrl();
            this.ApiSessionUR= getApiSessionUser(getUsRootEmail(), getUsRootPassword());
            this.ApiSessionUM= getApiSessionUser(getUsMigrateEmail(), getUsMigratePassword());
            this.apiKey = getApiKeyUsRoot();
            this.endpoint = url + "/api/collection";
            this.ColleccionRootName = "Personal";
            this.databaseProps= getDatabaseProps();
            this.newDbId = null;
            if (databaseProps.size() >= 5) {
                this.dbServer = databaseProps.get(0);
                this.dbName = databaseProps.get(1);
                this.dbuser = databaseProps.get(2);
                this.dbPass = databaseProps.get(3);
                this.dbPort = databaseProps.get(4);
            } else {
                throw new IllegalStateException("⚠️ Configuración de base de datos incompleta: " + databaseProps);
            }
            
            log.info("Configuración inicializada correctamente.");
        } 

  

    public static void main(String[] args) throws Exception {
    	LoggerUtil logutil = new LoggerUtil();
        logutil.initLogging();
        try {
        	MigrateMetabase ma = new MigrateMetabase();
        	ma.initSyncMetabase();
        	
        } catch (Exception e) {
            System.err.println("Error crítico al iniciar la aplicación: " + e.getMessage());
        }   
    }
    
    
    public void initSyncMetabase() throws Exception {
        this.log.info(String.format("METABASE_URL: %s", url));
        
//        newDbId = createDb_Config();
//
//        if (newDbId <= 0) {
//            throw new IllegalStateException("❌ No se pudo inicializar el ID de la base de datos. Valor actual: " + newDbId);
//        }
//        System.out.println("✔ Database ID inicializado correctamente: " + newDbId);
        
//        activeRootUserInPersonalRoot();
//	    migrateFromEstandarInPersonalRoot();
//	    migrateCardsFromEstandarInPersonalRoot();
//	    migrateDashboardFromEstandarInPersonalRoot();
//        removeRootUserInPersonalRoot();
        
	}
    
    
    public static void testConnection() throws IOException {
        String healthUrl = url.endsWith("/") ? url + "api/health" : url + "/api/health";
        HttpGet get = new HttpGet(healthUrl);
        
        try (CloseableHttpResponse response = HttpClients.createDefault().execute(get)) {
            System.out.println("Health check: " + response.getStatusLine());
            System.out.println("Response: " + EntityUtils.toString(response.getEntity()));
        }
    }
    
//  ##########################################
//  METDOOS PARA LA ARCHIVAR LOS GRAFICOS
//  ##########################################
    
    private static boolean isPersonalCollection(int collectionId, String userEmail, String session)
            throws IOException, JSONException {
        // Primero obtén el ID de la colección personal del usuario actual
        int personalCollectionId = getPersonalCollectionIdByUserEmail(userEmail, session);
        return collectionId== personalCollectionId;
    }


/// ########################################
/// METODOS PARA LA LIMPIEZA DE LOS GRAFICOS
/// ########################################

    public void cleanMigrateUserCollections(int parentId, CloseableHttpClient client,
    	    String session, String userEmail,
    	    int rootPersonalId)
    	throws IOException, JSONException, InterruptedException {

    	    // Validación de seguridad - asegurar que no estamos operando en el root
    	    if (parentId == rootPersonalId) {
    	        throw new SecurityException("ERROR CRÍTICO: Intento de limpiar la colección del root");
    	    }

    	    JSONArray items = getItemsFromCollection(parentId, client, session);

    	    for (int i = 0; i < items.length(); i++) {
    	        JSONObject item = items.getJSONObject(i);
    	        String model = item.getString("model");
    	        int itemId = item.getInt("id");

    	        // Obtener detalles completos con validación de ownership
    	        JSONObject fullItem = getItemDetailsWithOwnershipCheck(itemId, model, client, session, rootPersonalId);

    	        // Solo procesar si el item pertenece al usuario migrado
    	        if (fullItem != null) {
    	            String description = fullItem.optString("description", "").toLowerCase();

    	            if (description.contains("copia") || description.contains("automatico")) {
    	                if ("collection".equals(model)) {
    	                    // Limpieza recursiva
    	                    cleanMigrateUserCollections(itemId, client, session, userEmail, rootPersonalId);
    	                    archiveCollection(itemId, client, session, userEmail);
    	                } else {
    	                    archiveItmesFromPersonal(itemId, client, session, model);
    	                }
    	                System.out.println("🗑️ Archivando " + model + " ID " + itemId);
    	            } else {
    	                System.out.println("ℹ️ Conservando " + model + " ID " + itemId);
    	            }
    	        }
    	    }
    	}
    
    private void archiveItmesFromPersonal(int itemId, CloseableHttpClient client, String session, String type)
    	    throws IOException, InterruptedException, JSONException {


    	        String endpoint = url + "/api/" + type + "/" + itemId;
    		    int maxRetries = 3;
    	        
    	        System.out.println("🗑️ Archivando item ID: " + itemId);
    	        HttpDelete delete = new HttpDelete(endpoint);
    	        delete.setHeader("X-Metabase-Session", session);

    	        try (CloseableHttpResponse response = client.execute(delete)) {
    	            int status = response.getStatusLine().getStatusCode();

    	            if (status == 204) {
    	                System.out.println("✅ " + type + " eliminado: " + itemId);
    	                return;
    	            } else if (status == 404) {
    	                System.out.println("ℹ️ " + type + " " + itemId + " no existe (posiblemente ya fue eliminado)");
    	                return;
    	            }
    	        }
    	        throw new IOException("No se pudo eliminar el " + type + " " + itemId + " después de " + maxRetries + " intentos");
    	    }
    public void archiveCollection(int collectionId, CloseableHttpClient client, String session, String userEmail) 
            throws IOException, InterruptedException, JSONException {
        
    	if (isPersonalCollection(collectionId, userEmail, session)) {
            System.out.println("⚠️ No se puede archivar una colección personal (ID: " + collectionId + ")");
            return;
        }  	
        String endpoint = url + "/api/collection/" + collectionId;
        System.out.println("🗑️ Archivando colección ID: " + collectionId);
        
        HttpPut put = new HttpPut(endpoint);
        put.setHeader("X-Metabase-Session", session);
        put.setHeader("Content-Type", "application/json");
        
        
        // Cuerpo para archivar la colección
        JSONObject body = new JSONObject().put("archived", true);
        put.setEntity(new StringEntity(body.toString(), StandardCharsets.UTF_8));
        
        try (CloseableHttpResponse response = client.execute(put)) {
            int status = response.getStatusLine().getStatusCode();
            
            if (status == 200) {
                System.out.println("✅ Colección archivada exitosamente");
            } else {
                String responseBody = EntityUtils.toString(response.getEntity());
                throw new IOException("Error al archivar. Código: " + status + ", Respuesta: " + responseBody);
            }
        }
        
        Thread.sleep(300); 
    }
    
    public static JSONArray getItemsFromCollection(int collectionId, CloseableHttpClient client, String apiSession) 
	        throws IOException, JSONException {
	    
	    String endpoint = url + "/api/collection/" + collectionId + "/items";
	    HttpGet get = new HttpGet(endpoint);
	    get.setHeader("X-Metabase-Session", apiSession);

	    try (CloseableHttpResponse response = client.execute(get)) {
	        String responseString = EntityUtils.toString(response.getEntity());
	        JSONObject jsonResponse = new JSONObject(responseString);
	        
	        // Normalizar estructura para tener siempre el mismo formato
	        JSONArray items = jsonResponse.getJSONArray("data");
	        JSONArray normalizedItems = new JSONArray();
	        
	        for (int i = 0; i < items.length(); i++) {
	            JSONObject item = items.getJSONObject(i);
	            JSONObject normalized = new JSONObject();
	            
	            // Mover campos relevantes al nivel superior
	            if (item.has("model")) {
	                normalized.put("model", item.getString("model"));
	            } else if (item.has("item") && item.getJSONObject("item").has("model")) {
	                normalized.put("model", item.getJSONObject("item").getString("model"));
	            }
	            
	            // Copiar otros campos necesarios
	            for (String key : new String[]{"id", "name", "description"}) {
	                if (item.has(key)) {
	                    normalized.put(key, item.get(key));
	                } else if (item.has("item") && item.getJSONObject("item").has(key)) {
	                    normalized.put(key, item.getJSONObject("item").get(key));
	                }
	            }   
	            normalizedItems.put(normalized);
	        }
	        return normalizedItems;
	    }
	}


	private JSONObject getItemDetailsWithOwnershipCheck(int itemId, String model,
	    CloseableHttpClient client,
	    String session, int rootPersonalId)
	throws IOException, JSONException {
	    JSONObject fullItem = getItemDetails(itemId, model, client, session);

	    // Verificar si pertenece al root
	    if (isItemOwnedByRoot(fullItem, model, rootPersonalId)) {
	        System.out.println("🔒 Protegido: Item " + itemId + " pertenece al root");
	        return null;
	    }
	    return fullItem;
	}

	private boolean isItemOwnedByRoot(JSONObject item, String model, int rootPersonalId) {
	    try {
	        // Para colecciones
	        if ("collection".equals(model)) {
	            return item.getInt("id") == rootPersonalId || 
	                   item.optInt("personal_owner_id", -1) > 0;
	        }
	        // Para cards/dashboards - verificamos si está en la colección del root
	        return item.optInt("collection_id", -1) == rootPersonalId;
	    } catch (Exception e) {
	        System.err.println("Error verificando propiedad del item: " + e.getMessage());
	        return false; // En caso de error, asumir que no es del root
	    }
	}    
	
//  ##########################################
//  METDOOS PARA DAR/QUITAR ACCESO A SER ROOT MIENTRAS EJECUTA EL PROGRAMA
//  ##########################################
	
//	---
//	private static void giveRootAccessUser(String targetEmail,
//		    String apiSession,
//		    CloseableHttpClient client) throws IOException, JSONException {
//
//		    String endpoint = url + "/api/user";
//		    HttpGet get = new HttpGet(endpoint);
//		    get.setHeader("X-Metabase-Session", apiSession);
//
//		    try (CloseableHttpResponse response = client.execute(get)) {
//		        String json = EntityUtils.toString(response.getEntity());
//		        JSONObject jsonResponse = new JSONObject(json);
//		        JSONArray items = jsonResponse.getJSONArray("data");
//
//		        for (int i = 0; i < items.length(); i++) {
//		            JSONObject item = items.getJSONObject(i);
//
//		            if (targetEmail.equals(item.getString("email"))) {
//		                System.out.println("Usuario encontrado: " + item.getString("email"));
//
//		                // Obtener la lista actual de group_ids del usuario
//		                JSONArray groupIds = item.getJSONArray("group_ids");
//		                boolean isAdmin = false;
//
//		                // Verificar si el usuario ya es parte del grupo de administradores (ID 1)
//		                for (int j = 0; j < groupIds.length(); j++) {
//		                    if (groupIds.getInt(j) == 2) {
//		                        isAdmin = true;
//		                        break;
//		                    }
//		                }
//
//		                if (!isAdmin) {
//		                    System.out.println("El usuario no es administrador. Procediendo a añadir el permiso.");
//
//		                    // Añadir el ID del grupo de administradores (1) a la lista
//		                    groupIds.put(2);
//
//		                    int userId = item.getInt("id");
//		                    String updateEndpoint = url + "/api/user/" + userId;
//		                    HttpPut put = new HttpPut(updateEndpoint);
//		                    put.setHeader("X-Metabase-Session", apiSession);
//		                    put.setHeader("Content-Type", "application/json");
//
//		                    JSONObject body = new JSONObject();
//		                    body.put("group_ids", groupIds);
//
//		                    StringEntity entity = new StringEntity(body.toString());
//		                    put.setEntity(entity);
//
//		                    try (CloseableHttpResponse putResponse = client.execute(put)) {
//		                        int statusCode = putResponse.getStatusLine().getStatusCode();
//		                        if (statusCode == 200) {
//		                            System.out.println("Permisos de root otorgados al usuario " + targetEmail + " con éxito.");
//		                        } else {
//		                            System.out.println("Error al actualizar permisos. Código de estado: " + statusCode);
//		                            System.out.println("Respuesta del servidor: " + EntityUtils.toString(putResponse.getEntity()));
//		                        }
//		                    }
//		                } else {
//		                    System.out.println("El usuario " + targetEmail + " ya es administrador. No se requiere ninguna acción.");
//		                }
//		                break;
//		            }
//		        }
//		    }
//		}
	private static void giveRootAccessUser(String targetEmail, String apiSession, CloseableHttpClient client) 
	        throws IOException, JSONException {
	    System.out.println("Buscando usuario con el email: " + targetEmail + "...");

	    String endpoint = url + "/api/user";
	    HttpGet get = new HttpGet(endpoint);
	    get.setHeader("X-Metabase-Session", apiSession);

	    try (CloseableHttpResponse response = client.execute(get)) {
	        String json = EntityUtils.toString(response.getEntity());
	        JSONObject jsonResponse = new JSONObject(json);
	        JSONArray items = jsonResponse.getJSONArray("data");
	        System.out.println(items.toString(2));

	        for (int i = 0; i < items.length(); i++) {
	            JSONObject item = items.getJSONObject(i);

	            if (targetEmail.equals(item.getString("email"))) {
	                System.out.println("✅ Usuario encontrado: " + targetEmail);

	                int userId = item.getInt("id");
	                String updateEndpoint = url + "/api/user/" + userId;
	                HttpPut put = new HttpPut(updateEndpoint);
	                put.setHeader("X-Metabase-Session", apiSession);
	                put.setHeader("Content-Type", "application/json");

	                // Recuperar grupos actuales
	                JSONArray groupIds = item.optJSONArray("group_ids");
	                if (groupIds == null) {
	                    groupIds = new JSONArray();
	                }

	                // Verificar si ya está en el grupo 2
	                boolean hasRoot = false;
	                for (int j = 0; j < groupIds.length(); j++) {
	                    if (groupIds.getInt(j) == 2) {
	                        hasRoot = true;
	                        break;
	                    }
	                }

	                if (!hasRoot) {
	                    System.out.println("➡️ Añadiendo grupo root (2) al usuario.");
	                    groupIds.put(2);
	                } else {
	                    System.out.println("ℹ️ El usuario ya pertenece al grupo root (2). No se requiere acción.");
	                    return;
	                }

	                // Construir el body final
	                JSONObject body = new JSONObject();
	                body.put("group_ids", groupIds);

	                StringEntity entity = new StringEntity(body.toString(), StandardCharsets.UTF_8);
	                put.setEntity(entity);

	                try (CloseableHttpResponse putResponse = client.execute(put)) {
	                    int statusCode = putResponse.getStatusLine().getStatusCode();
	                    String responseBody = EntityUtils.toString(putResponse.getEntity());

	                    if (statusCode == 200) {
	                        System.out.println("🎉 Grupo root añadido correctamente al usuario.");
	                    } else {
	                        System.out.println("❌ Error al actualizar permisos. Código: " + statusCode);
	                        System.out.println("Respuesta: " + responseBody);
	                    }
	                }
	                return;
	            }
	        }

	        System.out.println("❌ Usuario no encontrado: " + targetEmail);
	    }
	}



	
	private static void removeRootAccessUser(String targetEmail,
		    String apiSession,
		    CloseableHttpClient client) throws IOException, JSONException {

		    String endpoint = url + "/api/user";
		    HttpGet get = new HttpGet(endpoint);
		    get.setHeader("X-Metabase-Session", apiSession);

		    try (CloseableHttpResponse response = client.execute(get)) {
		        String json = EntityUtils.toString(response.getEntity());
		        JSONObject jsonResponse = new JSONObject(json);
		        JSONArray items = jsonResponse.getJSONArray("data");

		        for (int i = 0; i < items.length(); i++) {
		            JSONObject item = items.getJSONObject(i);

		            if (targetEmail.equals(item.getString("email"))) {
		                System.out.println("Usuario encontrado: " + item.getString("email"));

		                JSONArray currentGroupIds = item.getJSONArray("group_ids");
		                List < Integer > newGroupIds = new ArrayList < > ();
		                boolean wasAdmin = false;

		                // Iterar sobre los grupos actuales y añadir solo los que no son de administrador (ID 1)
		                for (int j = 0; j < currentGroupIds.length(); j++) {
		                    int groupId = currentGroupIds.getInt(j);
		                    if (groupId == 1) {
		                        wasAdmin = true;
		                    } else {
		                        newGroupIds.add(groupId);
		                    }
		                }

		                // Si el usuario era administrador, se procede con la actualización
		                if (wasAdmin) {
		                    System.out.println("El usuario es administrador. Procediendo a revocar los permisos.");

		                    int userId = item.getInt("id");
		                    String updateEndpoint = url + "/api/user/" + userId;
		                    HttpPut put = new HttpPut(updateEndpoint);
		                    put.setHeader("X-Metabase-Session", apiSession);
		                    put.setHeader("Content-Type", "application/json");

		                    JSONObject body = new JSONObject();
		                    body.put("group_ids", new JSONArray(newGroupIds));

		                    StringEntity entity = new StringEntity(body.toString());
		                    put.setEntity(entity);

		                    try (CloseableHttpResponse putResponse = client.execute(put)) {
		                        int statusCode = putResponse.getStatusLine().getStatusCode();
		                        if (statusCode == 200) {
		                            System.out.println("Permisos de administrador revocados para " + targetEmail + " con éxito.");
		                        } else {
		                            System.out.println("Error al revocar permisos. Código de estado: " + statusCode);
		                            System.out.println("Respuesta del servidor: " + EntityUtils.toString(putResponse.getEntity()));
		                        }
		                    }
		                } else {
		                    System.out.println("El usuario " + targetEmail + " ya no es administrador. No se requiere ninguna acción.");
		                }

		                // Salir del bucle una vez que se procesa el usuario
		                break;
		            }
		        }
		    }
		}


//    ##########################################
//    METDOOS PARA LA COPIA DE LOS GRAFICOS
//    ##########################################

    public void migrateFromEstandarInPersonalRoot() throws Exception {
    	
        String rootEmail = getUsRootEmail();
        String rootPassword = getUsRootPassword();
        String targetEmail = getUsMigrateEmail();
        String targetPassword = getUsMigratePassword();

        String sessionRoot = getApiSessionUser(rootEmail, rootPassword);
        String sessionTarget = getApiSessionUser(targetEmail, targetPassword);

        int rootPersonalId = getPersonalCollectionIdByUserEmail(rootEmail, sessionRoot);
        int targetPersonalId = getPersonalCollectionIdByUserEmail(targetEmail, sessionTarget);
        
        JSONArray rootPersonalItems = getCollectionItemsRecursively(rootPersonalId, sessionRoot, url);
        
        try (CloseableHttpClient client = HttpClients.createDefault()) {

        	// 2. Limpiar la coleccion  personal del ususario a migrar antes de la migracion
           System.out.println("🗑️ Limpiando la colección personal del usuario migrado (ID: " + targetPersonalId + ")...");
           cleanMigrateUserCollections(targetPersonalId, client, sessionTarget, targetEmail, rootPersonalId);
           System.out.println("✅ Limpieza completada.");

           // 3. Start migration after cleanup
           System.out.println("🚀 Iniciando migración de Colecciones...");         
           migrateCollectionsRecursively(rootPersonalItems, targetPersonalId, "/Personal", client, sessionRoot, sessionTarget, targetEmail);           
        }        
    }
	public void activeRootUserInPersonalRoot() throws Exception {
			    	
	    String rootEmail = getUsRootEmail();
	    String rootPassword = getUsRootPassword();
	    String targetEmail = getUsMigrateEmail();
	    String sessionRoot = getApiSessionUser(rootEmail, rootPassword);
	
	    try (CloseableHttpClient client = HttpClients.createDefault()) {    	
	        	// 1- Cambiar los permisos al Usuario 
	        	giveRootAccessUser(targetEmail, sessionRoot, client);
	        }
	    }
	
	public void removeRootUserInPersonalRoot() throws Exception {
	    	
	        String rootEmail = getUsRootEmail();
	        String rootPassword = getUsRootPassword();
	        String targetEmail = getUsMigrateEmail();	
	        String sessionRoot = getApiSessionUser(rootEmail, rootPassword);	
	        try (CloseableHttpClient client = HttpClients.createDefault()) {
	        	
	        	// 1- Cambiar los permisos al Usuario 
	        	removeRootAccessUser(targetEmail, sessionRoot, client);
	        }
	    }

    public static JSONArray getUsersRecursively(String apiSession) throws IOException, JSONException {
        String endpoint = url + "/api/user";
        JSONArray Users = new JSONArray();

        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-Metabase-Session", apiSession);

            try (CloseableHttpResponse response = client.execute(get)) {
                String responseString = EntityUtils.toString(response.getEntity());
                System.out.println("Respuesta en crudo: " + responseString); // Debug clave

                // Verifica si es JSON válido
                if (!responseString.trim().startsWith("{")) {
                    throw new JSONException("Respuesta no es JSON: " + responseString);
                }

                JSONObject jsonResponse = new JSONObject(responseString);
                if (jsonResponse.has("data")) {
                    Users = jsonResponse.getJSONArray("data");
                }
            }
        }
        return Users;
    }


    
    
    public void migrateCardsFromEstandarInPersonalRoot() throws Exception {
        String rootEmail = getUsRootEmail();
        String rootPassword = getUsRootPassword();
        String targetEmail = getUsMigrateEmail();
        String targetPassword = getUsMigratePassword();

        String sessionRoot = getApiSessionUser(rootEmail, rootPassword);
        String sessionTarget = getApiSessionUser(targetEmail, targetPassword);

        int rootPersonalId = getPersonalCollectionIdByUserEmail(rootEmail, sessionRoot);
             
        for (Map.Entry<Integer, Integer> entry : collectionIdMap.entrySet()) {
            Integer sourceId = entry.getKey();
            Integer targetId = entry.getValue();
            System.out.println("Source ID: " + sourceId + " → Target ID: " + targetId);
        }
	    
        try (CloseableHttpClient client = HttpClients.createDefault()) {
//        	JSONArray targetPersonalItemsUpdated = getCollectionItemsRecursively(targetPersonalId, sessionTarget, url);
        	JSONArray rootPersonalItems = getCollectionItemsRecursively(rootPersonalId, sessionRoot, url);

	        // 2. Start migration after cleanup
	        System.out.println("🚀 Iniciando migración de Cards...");   
	        duplicateCardsRespectingHierarchy(rootPersonalItems, client, sessionRoot, sessionTarget, targetEmail, this.cardIdMapping);
//	        printItemsRecursively(rootPersonalItems, "");
        }
    }
    
    public void migrateDashboardFromEstandarInPersonalRoot() throws Exception {
    	String rootEmail = getUsRootEmail();
        String rootPassword = getUsRootPassword();
        String targetEmail = getUsMigrateEmail();
        String targetPassword = getUsMigratePassword();

        String sessionRoot = getApiSessionUser(rootEmail, rootPassword);
        String sessionTarget = getApiSessionUser(targetEmail, targetPassword);

        int rootPersonalId = getPersonalCollectionIdByUserEmail(rootEmail, sessionRoot);             
        try (CloseableHttpClient client = HttpClients.createDefault()) {
        	
//        	// 1- Cambiar los permisos al Usuario 
//        	boolean success = giveRootAccessUser(rootEmail,targetEmail, sessionTarget, client, false);
//            System.out.println("¿Usuario actualizado sin root? " + success);
        	
            System.out.println("🚀 Iniciando migración de Dashboards...");
            JSONArray rootPersonalItems = getCollectionItemsRecursively(rootPersonalId, sessionRoot, url);
            
            // Llama a una nueva función que recorra las colecciones y clone los dashboards
            cloneDashboardsRespectingHierarchy(rootPersonalItems, client, sessionRoot, sessionTarget);
        }
    }
    public void cloneDashboardsRespectingHierarchy(
    	    JSONArray sourceCollections,
    	    CloseableHttpClient client,
    	    String sessionSource,
    	    String sessionTarget
    	) throws IOException, JSONException, InterruptedException {

    	    for (int i = 0; i < sourceCollections.length(); i++) {
    	        JSONObject sourceCollection = sourceCollections.getJSONObject(i);
    	        cloneDashboardsInCollection(sourceCollection, client, sessionSource, sessionTarget);
    	    }
    	}

    	private void cloneDashboardsInCollection(
    	    JSONObject sourceCollection,
    	    CloseableHttpClient client,
    	    String sessionSource,
    	    String sessionTarget
    	) throws IOException, JSONException, InterruptedException {

    	    int sourceId = sourceCollection.getInt("id");
    	    Integer targetCollectionId = collectionIdMap.get(sourceId);
    	    
    	    // Si no se encuentra la colección de destino, no podemos clonar los dashboards
    	    if (targetCollectionId == null) {
    	        System.out.println("⚠️ No se encontró la colección de destino para ID de origen: " + sourceId + ". Saltando dashboards.");
    	        return;
    	    }

    	    // Obtener los items (dashboards y cards) de la colección de origen
    	    JSONArray sourceItems = getItemsFromCollection(sourceId, client, sessionSource);

    	    // Iterar sobre los items y clonar solo los dashboards
    	    for (int i = 0; i < sourceItems.length(); i++) {
    	        JSONObject item = sourceItems.getJSONObject(i);
    	        if ("dashboard".equals(item.getString("model"))) {
    	            int sourceDashboardId = item.getInt("id");
    	            System.out.println("Encontrado dashboard para clonar: " + item.getString("name"));
    	            cloneDashboard(sourceDashboardId, targetCollectionId, client, sessionSource, sessionTarget, this.cardIdMapping);
    	        }
    	    }

    	    // Recorrer subcolecciones de manera recursiva
    	    JSONArray subcollections = getSubcollections(sourceId, client, sessionSource);
    	    for (int i = 0; i < subcollections.length(); i++) {
    	        cloneDashboardsInCollection(subcollections.getJSONObject(i), client, sessionSource, sessionTarget);
    	    }
    	}
 // Método 'cloneDashboard' que usa el mapeo de cards ya creado.
    public static void cloneDashboard(int sourceDashboardId, int targetCollectionId, CloseableHttpClient client, String sourceSession, String targetSession, Map<Integer, Integer> cardIdMapping) throws IOException, JSONException, InterruptedException {
        // 1. Obtener información del dashboard original
        JSONObject originalDashboard = getDashboardInfo(sourceDashboardId, client, sourceSession);

        // 2. Crear nuevo dashboard en el destino
        JSONObject newDashboard = createDashboard(originalDashboard, targetCollectionId, client, targetSession);
        int newDashboardId = newDashboard.getInt("id");
        
        System.out.println("✅ Dashboard creado: " + newDashboard.getString("name") + " → ID nuevo: " + newDashboardId);

        // 3. Actualizar el dashboard clonado con la estructura original y los nuevos IDs de cards
        updateDashboardWithOriginalStructure(
                newDashboardId,
                originalDashboard,
                targetCollectionId,
                cardIdMapping, // 🚨 Aquí se usa el mapa ya lleno
                client,
                targetSession
        );
        System.out.println("✅ Dashboard actualizado con las cards correctas");
    }

    void printItemsRecursively(JSONArray items, String indent) throws JSONException {
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            System.out.println(indent + "- " + item.optString("name") + " (" + item.optString("model") + ")");
            if (item.has("children")) {
                printItemsRecursively(item.getJSONArray("children"), indent + "  ");
            }
        }
    }

   

    private JSONObject getItemDetails(int itemId, String model, CloseableHttpClient client, String session) 
            throws IOException, JSONException {
        
        String endpoint = url + "/api/" + model + "/" + itemId;
        HttpGet get = new HttpGet(endpoint);
        get.setHeader("X-Metabase-Session", session);

        try (CloseableHttpResponse response = client.execute(get)) {
            String json = EntityUtils.toString(response.getEntity());
            return new JSONObject(json);
        }
    }
    
    public JSONArray getPersonalCollectionItemsRecursively(
            int collectionId,
            CloseableHttpClient client,
            String apiSession,
            String url,
            String userEmail  // Nuevo parámetro para identificar al usuario dueño

    ) throws IOException, JSONException {

        return getCollectionItemsRecursively(collectionId, client, apiSession, url, true,userEmail);
    }

    private JSONArray getCollectionItemsRecursively(
            int collectionId,
            CloseableHttpClient client,
            String apiSession,
            String url,
            boolean isRoot,
            String userEmail  // Nuevo parámetro para identificar al usuario dueño

    ) throws IOException, JSONException {

        String endpoint = url + "/api/collection/" + collectionId + "/items";
        JSONArray result = new JSONArray();

        // Solo validar si es Personal en la primera llamada (nivel raíz)
        if (isRoot && !isPersonalCollection(collectionId, userEmail, apiSession)) {
            System.out.println("⚠️ No es una colección personal válida para " +userEmail+" (ID: " + collectionId + ")");
            return null;
        }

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
                    String description = item.optString("description", ""); 
                    JSONArray children = getCollectionItemsRecursively(
                            subCollectionId,
                            client,
                            apiSession,
                            url,
                            false, // ya no es raíz
                            userEmail
                    );

                    JSONObject collection = new JSONObject();
                    collection.put("id", subCollectionId);
                    collection.put("name", collectionName);
                    collection.put("type", "collection"); // ✅ siempre tendrá type
                    collection.put("description", description); // ✅ siempre tendrá type
                    collection.put("children", children);

                    result.put(collection);

                } else if ("card".equals(model) || "dashboard".equals(model) || "dataset".equals(model))  {
                    JSONObject cardOrDashboard = new JSONObject();
                    cardOrDashboard.put("id", item.getInt("id"));
                    cardOrDashboard.put("name", item.optString("name"));
                    cardOrDashboard.put("type", model);

                    result.put(cardOrDashboard);
                }
            }
        }

        return result;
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
    
    public static JSONArray getCollectionItemsRecursively(int collectionId, String apiSession, String url) throws IOException, JSONException {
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
    
		
	public void migrateCollectionsRecursively(JSONArray sourceCollections, int targetPersonalId, String currentPath,
	        CloseableHttpClient client, String sessionSource, String sessionTarget, String userEmail) throws IOException, JSONException, InterruptedException {
	    
	    for (int i = 0; i < sourceCollections.length(); i++) {
	        JSONObject sourceCollection = sourceCollections.getJSONObject(i);
	        migrateCollectionsRecursively(sourceCollection, targetPersonalId, currentPath, 
	                                    client, sessionSource, sessionTarget, userEmail);
	    }
	}
	
	public void migrateCollectionsRecursively(JSONObject sourceCollection, int targetPersonalId, String currentPath,
	        CloseableHttpClient client, String sessionSource, String sessionTarget, String userEmail) throws IOException, JSONException, InterruptedException {
	    
	    String name = sourceCollection.getString("name");
	    int sourceId = sourceCollection.getInt("id");
	    String newPath = currentPath + "/" + name;
	    
	    // Crear nueva colección
	    Integer targetCollectionId = createCollection(name, targetPersonalId, newPath, client, sessionTarget);
	    name= name.substring(0, 1).toUpperCase() + name.substring(1);
	    
	    System.out.println("✅ Colección creada: " + name + " (Ruta: " + newPath + ")");

	    // Copiar items (cards/dashboards)
	    JSONArray sourceItems = getItemsFromCollection(sourceId, client, sessionSource);
	    
	    collectionIdMap.put(sourceId, targetCollectionId);

	    for (int i = 0; i < sourceItems.length(); i++) {
	        int collectionId = sourceCollection.getInt("id");
	        
	        if (isPersonalCollection(collectionId, userEmail, sessionTarget)) {
	        		            System.out.println("⚠️ Omisión: Colección personal ID " + collectionId + " para el usuario " + userEmail);
	            continue; // Omitir colecciones personales
	        }
	        
	    }
	    // Migrar subcolecciones recursivamente
	    JSONArray subcollections = getSubcollections(sourceId, client, sessionSource);
	    for (int i = 0; i < subcollections.length(); i++) {
	        JSONObject subcollection = subcollections.getJSONObject(i);
	        migrateCollectionsRecursively(subcollection, targetCollectionId, newPath, 
	                                    client, sessionSource, sessionTarget, userEmail);
	    }
	}
    
    public Integer findTargetCollectionId(String name, int parentId, String sessionTarget, CloseableHttpClient client) 
            throws IOException, JSONException {

        // Obtener items de la colección padre en target
        JSONArray items = getItemsFromCollection(parentId, client, sessionTarget);

        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            String model = item.getString("model");
            String itemName = item.getString("name");
            if ("collection".equals(model) && itemName.equalsIgnoreCase(name)) {
                return item.getInt("id");
            }
        }
        throw new IOException("No se encontró la colección destino: " + name + " bajo el padre ID " + parentId);
    }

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
	
	public int getItemIdByName(String name, String type, int collectionId, 
	        CloseableHttpClient client, String session) throws IOException, JSONException {
	    
	    JSONArray items = getItemsFromCollection(collectionId, client, session);
	    for (int i = 0; i < items.length(); i++) {
	        JSONObject item = items.getJSONObject(i);
	        if (item.getString("name").equalsIgnoreCase(name) && 
	            item.getString("model").equalsIgnoreCase(type)) {
	            return item.getInt("id");
	        }
	    }
	    throw new IOException("Item no encontrado: " + name + " (" + type + ")");
	}
	
	public void duplicateCardsRespectingHierarchy(
	        JSONArray sourceCollections, 
	        CloseableHttpClient client, 
	        String sessionSource, 
	        String sessionTarget, 
	        String userEmail,
	        Map<Integer,Integer> cardIdMapping   // <--- agregar aquí
	) throws IOException, JSONException, InterruptedException {

	    for (int i = 0; i < sourceCollections.length(); i++) {
	        JSONObject sourceCollection = sourceCollections.getJSONObject(i);
	        duplicateCardsInCollection(sourceCollection, client, sessionSource, sessionTarget, userEmail, cardIdMapping);
	    }
	}


	private void duplicateCardsInCollection(
		    JSONObject sourceCollection, 
		    CloseableHttpClient client, 
		    String sessionSource, 
		    String sessionTarget, 
		    String userEmail,
		    Map<Integer,Integer> cardIdMapping   // <--- nuevo parámetro
		) throws IOException, JSONException {

		    int sourceId = sourceCollection.getInt("id");
		    JSONArray sourceItems = getItemsFromCollection(sourceId, client, sessionSource);

		    Integer targetCollectionId = collectionIdMap.get(sourceId);
		    if (targetCollectionId == null) return;

		    for (int i = 0; i < sourceItems.length(); i++) {
		        JSONObject item = sourceItems.getJSONObject(i);
		        if ("card".equals(item.getString("model"))) {
		            int sourceCardId = item.getInt("id");
		            Integer newCardId = duplicateCard(sourceCardId, targetCollectionId, client, sessionSource, sessionTarget);
		            if (newCardId != null) {
		                cardIdMapping.put(sourceCardId, newCardId);
		            }
		        }
		    }

		    // recursivo en subcolecciones
		    JSONArray subcollections = getSubcollections(sourceId, client, sessionSource);
		    for (int i = 0; i < subcollections.length(); i++) {
		        duplicateCardsInCollection(subcollections.getJSONObject(i), client, sessionSource, sessionTarget, userEmail, cardIdMapping);
		    }
		}

	private static Integer duplicateCard(
		    int sourceCardId,
		    int targetCollectionId,
		    CloseableHttpClient client, 
		    String sessionSource, 
		    String sessionTarget
		) throws JSONException, IOException {
		    
		    HttpGet get = new HttpGet(url + "/api/card/" + sourceCardId);
		    get.setHeader("X-Metabase-Session", sessionSource);

		    JSONObject originalCard;
		    try (CloseableHttpResponse response = client.execute(get)) {
		        String json = EntityUtils.toString(response.getEntity());
		        originalCard = new JSONObject(json);
		    }

		    String nameItem = originalCard.getString("name");

		    if (!nameItem.toUpperCase().contains("SQL")) {
		        System.out.println("⏭️ Omitiendo gráfica '" + nameItem + "'");
		        return null;
		    }

		    originalCard.put("collection_id", targetCollectionId);
		    originalCard.put("description", "Copia automática");
		    originalCard.put("metadata", false);

		    if (newDbId != null && newDbId > 0) {
		        JSONObject datasetQuery = originalCard.has("dataset_query")
		            ? originalCard.getJSONObject("dataset_query")
		            : new JSONObject().put("type", "query").put("query", new JSONObject());
		        datasetQuery.put("database", newDbId);
		        originalCard.put("dataset_query", datasetQuery);
		    }

		    HttpPost post = new HttpPost(url + "/api/card");
		    post.setHeader("Content-Type", "application/json");
		    post.setHeader("X-Metabase-Session", sessionTarget);
		    post.setEntity(new StringEntity(originalCard.toString(), "UTF-8"));

		    try (CloseableHttpResponse response = client.execute(post)) {
		        String result = EntityUtils.toString(response.getEntity());
		        JSONObject resJson = new JSONObject(result);

		        int newCardId = resJson.getInt("id");
		        String newCardName = resJson.getString("name");

		        System.out.println("✅ Card duplicada: " + newCardName + " → ID nuevo: " + newCardId);
		        return newCardId;
		    }
		}

//  ##########################################
//  METDOOS PARA LA CLONACION DE DASHBOARDS
//  ##########################################

    public static void cloneDashboardComplete(
            int sourceDashboardId,
            int targetCollectionId,
            CloseableHttpClient client,
            String sourceSession,
            String targetSession) throws IOException, JSONException, InterruptedException {

        System.out.println("Iniciando clonación completa del dashboard ID: " + sourceDashboardId);

        // 1. Obtener información del dashboard original
        JSONObject originalDashboard = getDashboardInfo(sourceDashboardId, client, sourceSession);

        // 2. Crear nuevo dashboard en el destino
        JSONObject newDashboard = createDashboard(originalDashboard, targetCollectionId, client, targetSession);
        int newDashboardId = newDashboard.getInt("id");

        // === 3. Mapeo de cards ===
        Map<Integer, Integer> cardIdMapping = new HashMap<>();
        Map<Integer, String> sourceCardNames = new HashMap<>();

        // Recolectar nombres de las cards originales
        JSONArray dashcards = originalDashboard.getJSONArray(
            originalDashboard.has("dashcards") ? "dashcards" : "cards"
        );
        System.out.println("Número de dashcards encontradas: " + dashcards.length());

        for (int i = 0; i < dashcards.length(); i++) {
            JSONObject dashcard = dashcards.getJSONObject(i);
            if (dashcard.has("card")) {
                JSONObject card = dashcard.getJSONObject("card");
                int oldCardId = card.getInt("id");
                String cardName = card.getString("name");
                System.out.printf("ID Antiguo: %d, Nombre: %s%n", oldCardId, cardName);
                sourceCardNames.put(oldCardId, cardName);
            }
        }

        // --- Esperar hasta que la colección destino tenga al menos una card ---
        Map<String, Integer> targetByName = new HashMap<>();
        int maxRetries = 10; // máximo intentos
        int delayMs = 500;   // medio segundo entre intentos

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            targetByName.clear();
            HttpGet getCardsReq = new HttpGet(url + "/api/collection/" + targetCollectionId + "/items");
            getCardsReq.setHeader("X-Metabase-Session", targetSession);

            try (CloseableHttpResponse resp = client.execute(getCardsReq)) {
                String json = EntityUtils.toString(resp.getEntity());
                JSONObject jsonResponse = new JSONObject(json);
                JSONArray items = jsonResponse.getJSONArray("data");

                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    if ("card".equals(item.optString("model"))) {
                        String name = item.optString("name", "").trim();
                        int id = item.getInt("id");
                        targetByName.put(name.toLowerCase(), id);
                    }
                }
            }

            if (!targetByName.isEmpty()) {
                System.out.printf("📋 Cards encontradas en destino después de %d intento(s)%n", attempt);
                break;
            }

            System.out.printf("⏳ Cards aún no disponibles (intento %d/%d), esperando %dms...%n",
                              attempt, maxRetries, delayMs);
            Thread.sleep(delayMs);
        }

        if (targetByName.isEmpty()) {
            System.out.println("⚠️ No se encontraron cards en la colección destino después de esperar.");
        }

        // Resolver mapeo con prints claros
        for (Map.Entry<Integer, String> entry : sourceCardNames.entrySet()) {
            int oldId = entry.getKey();
            String srcName = entry.getValue();
            Integer newId = targetByName.get(srcName.toLowerCase());

            if (newId != null) {
                cardIdMapping.put(oldId, newId);
                System.out.printf("MAP[OK] \"%s\": %d -> %d%n", srcName, oldId, newId);
            } else {
                System.out.printf("MAP[MISS] No encontré en destino una card con nombre \"%s\". (oldId=%d)%n",
                        srcName, oldId);
            }
        }

        // 4. Actualizar el dashboard clonado con la estructura original y los nuevos IDs de cards
        updateDashboardWithOriginalStructure(
                newDashboardId,
                originalDashboard,
                targetCollectionId,
                cardIdMapping,
                client,
                targetSession
        );
    }
    
       

    public static void getMaapingDashboard (int sourceDashboardId, int targetCollectionId, int targetDashboardId, CloseableHttpClient client, String sourceSession) throws IOException, JSONException {

        // Se declara un mapa para guardar el mapeo de IDs de origen a nombres.
        Map<Integer, String> sourceCardNames = new HashMap<>();

        JSONObject originalDashboard = getDashboardInfo(sourceDashboardId, client, sourceSession);
        JSONArray dashcards = originalDashboard.getJSONArray(originalDashboard.has("dashcards") ? "dashcards" : "cards");
        System.out.println("Número de dashcards encontradas: " + dashcards.length());

        // Primer bucle: Llenar el mapa con los IDs y nombres de las tarjetas de origen.
        for (int i = 0; i < dashcards.length(); i++) {
            JSONObject dashcard = dashcards.getJSONObject(i);
            if (dashcard.has("card")) {
                JSONObject card = dashcard.getJSONObject("card");
                int oldCardId = card.getInt("id");
                String cardOriginalName = card.getString("name");
                System.out.printf("ID Antiguo: %d, Nombre: %s%n", oldCardId, cardOriginalName);
                sourceCardNames.put(oldCardId, cardOriginalName); // Se añade al mapa
            }
        }

        // Se obtienen las tarjetas de la colección de destino.
        HttpGet get = new HttpGet(url + "/api/collection/" + targetCollectionId + "/items");
        get.setHeader("X-Metabase-Session", sourceSession);

        try (CloseableHttpResponse response = client.execute(get)) {
            String json = EntityUtils.toString(response.getEntity());
            JSONObject jsonResponse= new JSONObject(json);
            JSONArray targetCardsTargetCollection = jsonResponse.getJSONArray("data");
            
            
            // Se itera sobre las tarjetas de la colección de destino para encontrar coincidencias por nombre.
            for (int i = 0; i < targetCardsTargetCollection.length(); i++) {
                JSONObject targetCard = targetCardsTargetCollection.getJSONObject(i);

                // Se verifica si el objeto tiene un nombre y un tipo.
                if (targetCard.has("name") && "card".equals(targetCard.optString("model"))) {
                    String targetCardName = targetCard.getString("name");
                    
                    // Se busca el nombre de la tarjeta de destino en los valores del mapa.
                    // Si se encuentra, significa que hay una tarjeta con el mismo nombre en el origen.
                    if (sourceCardNames.containsValue(targetCardName)) {
                        int newCardId = targetCard.getInt("id");
                        System.out.printf("ID Nuevo en Dashboard Destino: %d, Nombre: %s%n", newCardId, targetCardName);
                    }
                }
            }
        }
    }
    
    public static void updateDashboardWithOriginalStructure(
            int newDashboardId,
            JSONObject originalDashboard,
            int targetCollectionId,
            Map<Integer, Integer> cardIdMapping,
            CloseableHttpClient client,
            String targetSession) throws IOException, JSONException {

        // Copia del original
        JSONObject updatedDashboard = new JSONObject(originalDashboard.toString());

        // 1) Campos que no queremos tocar
        updatedDashboard.remove("name");
        updatedDashboard.remove("description");

        // 2) Collection e ID del dashboard
        updatedDashboard.put("collection_id", targetCollectionId);
        updatedDashboard.put("id", newDashboardId);

        // 3) Actualizar dashcards con prints de trazabilidad
        if (updatedDashboard.has("dashcards")) {
            JSONArray dashcards = updatedDashboard.getJSONArray("dashcards");

            for (int i = 0; i < dashcards.length(); i++) {
                JSONObject dashcard = dashcards.getJSONObject(i);

                // --- card_id ---
                if (dashcard.has("card_id")) {
                    int oldCardId = dashcard.getInt("card_id");
                    if (cardIdMapping.containsKey(oldCardId)) {
                        int newCardId = cardIdMapping.get(oldCardId);
                        System.out.printf("DASHCARD[%d] card_id: %d -> %d%n", i, oldCardId, newCardId);
                        dashcard.put("card_id", newCardId);
                    } else {
                        System.out.printf("DASHCARD[%d] card_id: %d (sin mapeo, se mantiene)%n", i, oldCardId);
                    }
                } else {
                    System.out.printf("DASHCARD[%d] no tiene 'card_id' en el payload.%n", i);
                }

                // --- parameter_mappings ---
                if (dashcard.has("parameter_mappings")) {
                    JSONArray pms = dashcard.getJSONArray("parameter_mappings");
                    for (int j = 0; j < pms.length(); j++) {
                        JSONObject mapping = pms.getJSONObject(j);
                        if (mapping.has("card_id")) {
                            int oldCardId = mapping.getInt("card_id");
                            if (cardIdMapping.containsKey(oldCardId)) {
                                int newCardId = cardIdMapping.get(oldCardId);
                                System.out.printf("DASHCARD[%d].PM[%d] card_id: %d -> %d%n",
                                        i, j, oldCardId, newCardId);
                                mapping.put("card_id", newCardId);
                            }
                        }
                    }
                }

                // --- objeto 'card' embebido (solo informativo, Metabase ignora esto al actualizar) ---
                if (dashcard.has("card")) {
                    JSONObject card = dashcard.getJSONObject("card");
                    if (card.has("id")) {
                        int oldEmbedded = card.getInt("id");
                        if (cardIdMapping.containsKey(oldEmbedded)) {
                            int newEmbedded = cardIdMapping.get(oldEmbedded);
                            System.out.printf("DASHCARD[%d].card.id (embed): %d -> %d%n", i, oldEmbedded, newEmbedded);
                            card.put("id", newEmbedded);
                        } else {
                            System.out.printf("DASHCARD[%d].card.id (embed): %d (sin mapeo, informativo)%n", i, oldEmbedded);
                        }
                    }
                    card.put("collection_id", targetCollectionId);
                }
            }
        }

        // 4) collection embebido si existiera
        if (updatedDashboard.has("collection")) {
            updatedDashboard.getJSONObject("collection").put("id", targetCollectionId);
        }

        // 5) PUT final
        HttpPut put = new HttpPut(url + "/api/dashboard/" + newDashboardId);
        put.setHeader("X-Metabase-Session", targetSession);
        put.setHeader("Content-Type", "application/json");
        put.setEntity(new StringEntity(updatedDashboard.toString(), "UTF-8"));

        try (CloseableHttpResponse response = client.execute(put)) {
            int statusCode = response.getStatusLine().getStatusCode();
            String json = EntityUtils.toString(response.getEntity());

            if (statusCode >= 200 && statusCode < 300) {
                System.out.println("✅ Dashboard actualizado exitosamente");
            } else {
                throw new IOException("Error al actualizar dashboard. Código: " + statusCode + ", Respuesta: " + json);
            }
        }
    }

    
    
 // Métodos auxiliares necesarios
    private static JSONObject getDashboardInfo(int dashboardId, CloseableHttpClient client, String session) throws IOException, JSONException {
        HttpGet get = new HttpGet(url + "/api/dashboard/" + dashboardId);
        get.setHeader("X-Metabase-Session", session);
        
        try (CloseableHttpResponse response = client.execute(get)) {
            String json = EntityUtils.toString(response.getEntity());
            return new JSONObject(json);
        }
    }

    
    private static JSONObject createDashboard(JSONObject originalDashboard, int targetCollectionId,
    		CloseableHttpClient client, String session) throws IOException, JSONException {
        
        JSONObject newDashboard = new JSONObject();
        newDashboard.put("name", originalDashboard.getString("name"));
        newDashboard.put("description", "Copia automática desde Java");
        newDashboard.put("collection_id", targetCollectionId);
        
        HttpPost post = new HttpPost(url + "/api/dashboard");
        post.setHeader("X-Metabase-Session", session);
        post.setHeader("Content-Type", "application/json");
        post.setEntity(new StringEntity(newDashboard.toString(), "UTF-8"));
        
        try (CloseableHttpResponse response = client.execute(post)) {
            String json = EntityUtils.toString(response.getEntity());
            return new JSONObject(json);
        }
    }
 
    	
    
   
    public static String getPersonalCollectionId(String session) throws IOException, JSONException {

	    try (CloseableHttpClient client = HttpClients.createDefault()) {
	        HttpGet get = new HttpGet(endpoint);
	        get.setHeader("X-Metabase-Session", session);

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
    
//  ############################################################
//  METODOS DE LA CREACION DE LA BASE DE DATOS SEGUN EL USUARIO
//  ############################################################
        
    public static int createDb_Config() throws IOException, JSONException {
        endpoint = url + "/api/user";
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpoint);
            get.setHeader("X-Metabase-Session", ApiSessionUM);

            try (CloseableHttpResponse response = client.execute(get)) {
                String userinfo = EntityUtils.toString(response.getEntity());
                JSONObject jsonResponse = new JSONObject(userinfo);
                JSONArray dbConfig = jsonResponse.getJSONArray("data");

                for (int i = 0; i < dbConfig.length(); i++) {
                    JSONObject dbConfigobj = dbConfig.getJSONObject(i);
                    if (dbConfigobj.getString("email").equalsIgnoreCase(getUsMigrateEmail())) {
                        System.out.println("Usuario encontrado: " + dbConfigobj.getString("email"));
                        System.out.println("Nombre de Usuario: " + dbConfigobj.getString("first_name"));
                        
                        // 🚀 Retornar el ID de la base creada o existente
                        return createDatabaseConnection(dbConfigobj, dbServer, dbName, dbuser, dbPass, dbPort, ApiSessionUM);
                    }
                }
            }
        }
        return -1; // No se encontró usuario o base
    }

        
    private static void deleteDatabase(int dbId, String SessionID) throws IOException {
        String endpoint = url + "/api/database/" + dbId;
        try (CloseableHttpClient client = HttpClients.createDefault()) {
            HttpDelete delete = new HttpDelete(endpoint);
            delete.setHeader("X-Metabase-Session", SessionID);

            try (CloseableHttpResponse resp = client.execute(delete)) {
                int statusCode = resp.getStatusLine().getStatusCode();
                if (statusCode == 204) {
                    System.out.println("Base de datos eliminada correctamente (ID " + dbId + ")");
                } else {
                    System.err.println("No se pudo eliminar la base de datos. Código: " + statusCode);
                }
            }
        }
    }

    
    private static int createDatabaseConnection(JSONObject userObj, String dbServer, String dbName, 
            String dbUser, String dbPass, String dbPort, String SessionID) throws IOException, JSONException {

        String endpointdb = url + "/api/database";
        try (CloseableHttpClient clientdb = HttpClients.createDefault()) {
            HttpGet get = new HttpGet(endpointdb);
            get.setHeader("X-Metabase-Session", SessionID);
            try (CloseableHttpResponse resp = clientdb.execute(get)) {
                String result = EntityUtils.toString(resp.getEntity());
                JSONObject jsonResponse = new JSONObject(result);
                JSONArray dbList = jsonResponse.getJSONArray("data");

                Integer existingId = null;
                Integer existingTargetId = null;
                boolean sameConfig = false;
                boolean sameNameExists = false;

                // 1. Buscar todas las bases relevantes
                for (int i = 0; i < dbList.length(); i++) {
                    JSONObject db = dbList.getJSONObject(i);
                    String existingName = db.optString("name", "");
                    JSONObject details = db.optJSONObject("details");
                    String detailCreator=db.optString("");
                    if (details == null) continue;
                    
                    

                    // Verificar base principal
                    if (existingName.equalsIgnoreCase(dbName)) {
                        sameNameExists = true;
                        existingId = db.optInt("id", -1);
                        sameConfig = details.optString("host", "").equals(dbServer)
                                && details.optString("dbname", "").equals(dbName)
                                && details.optString("user", "").equals(dbUser)
                                && details.optString("password", "").equals(dbPass)
                                && details.optString("port", "").equals(dbPort);
                    }
                    
                    // Verificar base Target
                    if (existingName.equalsIgnoreCase(dbName + "-Target")) {
                        existingTargetId = db.optInt("id", -1);
                    }
                }

                // 2. Manejar los diferentes casos
                // Caso 1: Configuración exacta ya existe - retornar ID existente
                if (existingId != null && sameConfig) {
                    System.out.println("✅ Base existente con misma configuración (ID " + existingId + "). No se hace nada.");
                    return existingId;
                }

                // Caso 2: Existe base con mismo nombre pero diferente configuración
                if (sameNameExists) {
                    // Eliminar base Target existente si existe
                    if (existingTargetId != null) {
                        System.out.println("♻️ Eliminando base Target existente (ID " + existingTargetId + ")");
                        deleteDatabase(existingTargetId, SessionID);
                    }
                    
                    // Crear nueva base Target y retornar su ID
                    String nameToUse = dbName + "-Target";
                    System.out.println("🔄 Creando base auxiliar: " + nameToUse);
                    int newTargetDbId = createDatabase(userObj, dbServer, dbName, dbUser, dbPass, dbPort, SessionID, nameToUse);
                    
                    // Aquí decides qué ID retornar:
                    // Opción A: Retornar el ID de la nueva base Target
                    return newTargetDbId;
                    
                    // Opción B: Si prefieres retornar el ID de la base principal (aunque tenga diferente config)
                    // return existingId != null ? existingId : newTargetDbId;
                }

                // Caso 3: Nombre no existe - crear nueva base normal y retornar su ID
                System.out.println("🆕 Creando nueva base: " + dbName);
                return createDatabase(userObj, dbServer, dbName, dbUser, dbPass, dbPort, SessionID, dbName);
            }
        }
    }

    // Método auxiliar simplificado (ya que la lógica principal está en createDatabaseConnection)
    private static int newDbId(Integer existingId) {    
        return existingId != null ? existingId : -1;
    }

    
    private static int createDatabase(JSONObject userObj, String dbServer, String dbName,
    	    String dbUser, String dbPass, String dbPort, String SessionID, String nameToUse) throws IOException, JSONException {
    	    String endpointdb = url + "/api/database";
    	    try (CloseableHttpClient clientdb = HttpClients.createDefault()) {
    	        HttpPost post = new HttpPost(endpointdb);
    	        post.setHeader("X-Metabase-Session", SessionID);
    	        post.setHeader("Content-Type", "application/json");

    	        JSONObject dbConfig = buildDatabaseConfig(userObj, dbServer, dbName, dbUser, dbPass, dbPort);
    	        dbConfig.put("name", nameToUse);

    	        StringEntity entity = new StringEntity(dbConfig.toString(), "UTF-8");
    	        post.setEntity(entity);

    	        try (CloseableHttpResponse resp = clientdb.execute(post)) {
    	            int statusCode = resp.getStatusLine().getStatusCode();
    	            if (statusCode == 200) {
    	                String responseBody = EntityUtils.toString(resp.getEntity());
    	                JSONObject createdDb = new JSONObject(responseBody);
    	                int newDbId = createdDb.optInt("id", -1);
    	                System.out.println("Base de datos '" + nameToUse + "' creada correctamente.");
    	                return newDbId;
    	            } else {
    	                String responseBody = EntityUtils.toString(resp.getEntity());
    	                System.err.println("❌ No se pudo crear la base de datos '" + nameToUse + "'. Código: " + statusCode);
    	                System.err.println("Respuesta del servidor: " + responseBody);
    	                return -1;
    	            }
    	        }
    	    }
    	}
	
    
    private static JSONObject buildDatabaseConfig(JSONObject userObj, String dbServer,
            String dbName, String dbUser, String dbPass, String dbPort)
            throws JSONException {

        return new JSONObject()
            .put("engine", "postgres")
            .put("name", dbName) // userObj.getString("first_name")
            .put("details", new JSONObject()
                .put("host", dbServer)
                .put("port", dbPort)
                .put("dbname", dbName)
                .put("user", dbUser)
                .put("password", dbPass)
                .put("ssl", false)
                .put("tunnel-enabled", false))
            .put("is_full_sync", true)
            .put("is_on_demand", false)
            .put("schedules", new JSONObject()
                .put("cache_field_values", new JSONObject()
                    .put("schedule_type", "daily")
                    .put("schedule_hour", 13)
                    .put("schedule_minute", 0))
                .put("metadata_sync", new JSONObject()
                    .put("schedule_type", "hourly")
                    .put("schedule_minute", 54))
            );
    }
    
    
    //  ############################################################
    //  METODOS GETTER Y SETTER PARA LOS PARAMETROS DE CONFIGURACIÓN
    //  ############################################################
	
    public static String genUUID() {
	    return java.util.UUID.randomUUID().toString().replace("-", "").toUpperCase();
	  }

    // Métodos existentes que se mantienen igual
    public static String getApiKeyUsRoot() throws IOException{
		String getApiKeyUsRoot = props.containsKey("URMETABASE_API_KEY") ? props.getProperty("URMETABASE_API_KEY") : "N/A";
		return getApiKeyUsRoot;
	}
    
    public static String getApiKeyUsMigrate() throws IOException{
		String getApiKeyUsMigrate = props.containsKey("UMMETABASE_API_KEY") ? props.getProperty("URMETABASE_API_KEY") : "N/A";
		return getApiKeyUsMigrate;
	}
	
	public static String getUsRootEmail() throws IOException{
		String getUsRootEmail = props.containsKey("METABASE_USROOT") ? props.getProperty("METABASE_USROOT") : "N/A";
		return getUsRootEmail;
	}
	public static String getUsRootPassword() throws IOException{
		String getUsRootPassword = props.containsKey("METABASE_USROOTPASS") ? props.getProperty("METABASE_USROOTPASS") : "N/A";
		return getUsRootPassword;
	}
	public static String getUsMigrateEmail() throws IOException{
		String getUsMigrateEmail = props.containsKey("METABASE_USMIGRATE") ? props.getProperty("METABASE_USMIGRATE") : "N/A";
		return getUsMigrateEmail;
	}
	public static String getUsMigratePassword() throws IOException{
		String getUsMigratePassword = props.containsKey("METABASE_USMIGRATEPASS") ? props.getProperty("METABASE_USMIGRATEPASS") : "N/A";
		return getUsMigratePassword;
	}
	
	public static String getUrl() throws IOException {
		String url = props.getProperty("METABASE_URL");
		return url;
	}

	public static String getApiSessionUser(String useremail, String userpassword) throws IOException, JSONException{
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
	
	public static List<String> getDatabaseProps() throws IOException {
		List<String> databaseProps = new ArrayList<>();
		String dbServer = props.containsKey("DBSERVER") ? props.getProperty("DBSERVER") : "N/A"; 
		String dbName= props.containsKey("DBNAME") ? props.getProperty("DBNAME") : "N/A"; 
		String dbUser = props.containsKey("DBUSER") ? props.getProperty("DBUSER") : "N/A";  
		String dbPassword = props.containsKey("DBPASS") ? props.getProperty("DBPASS") : "N/A";   
		String dbPort =  props.containsKey("DBPORT") ? props.getProperty("DBPORT") : "N/A";   
		databaseProps.add(dbServer);
		databaseProps.add(dbName);
		databaseProps.add(dbUser);
		databaseProps.add(dbPassword);
		databaseProps.add(dbPort);
		
		
		return databaseProps;
		
	}
}
