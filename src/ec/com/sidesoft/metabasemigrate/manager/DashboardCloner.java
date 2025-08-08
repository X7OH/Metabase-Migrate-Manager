package ec.com.sidesoft.metabasemigrate.manager;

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

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;

public class DashboardCloner {
    private static final Logger logger = Logger.getLogger(DashboardCloner.class);
    private final CloseableHttpClient httpClient;
    private final String baseUrl;
    private final String sessionToken;

    public DashboardCloner(String baseUrl, String sessionToken) {
        this.httpClient = HttpClients.createDefault();
        this.baseUrl = baseUrl;
        this.sessionToken = sessionToken;
    }

    public static void main(String[] args) {
        try {
            String baseUrl = "http://localhost:3000";
            String sessionToken = "d4d32f0c-b214-4ce5-bbb2-96190d5c7a78";
            int sourceCollectionId = 256;
            int sourceDashboardId = 9; // ID del dashboard original a clonar
            int targetCollectionId = 348;

            DashboardCloner cloner = new DashboardCloner(baseUrl, sessionToken);
            System.out.println("Iniciando la clonación del dashboard...");
            int newDashboardId = cloner.cloneDashboardCompletamente(sourceCollectionId, sourceDashboardId, targetCollectionId);
            System.out.println("¡Clonación completada! Nuevo dashboard creado con ID: " + newDashboardId);
        } catch (Exception e) {
            System.err.println("Ocurrió un error al clonar el dashboard.");
            e.printStackTrace();
        }
    }
	
    public int cloneDashboardCompletamente(int sourceCollectionId, int sourceDashboardId, int targetCollectionId) throws Exception {
        // 1. Obtener información del dashboard original
        System.out.println("\n--- Paso 1: Obteniendo información del dashboard original (ID: " + sourceDashboardId + ") ---");
        JSONObject originalDashboard = getDashboardInfo(sourceDashboardId);
        System.out.println("Dashboard original obtenido: " + originalDashboard.getString("name"));
        
        JSONArray originalDashcards = originalDashboard.getJSONArray("dashcards");
        System.out.println("Número de tarjetas en el dashboard original: " + originalDashcards.length());

        // 2. Mapear IDs de tarjetas
        System.out.println("\n--- Paso 2: Mapeando las tarjetas a la colección de destino (ID: " + targetCollectionId + ") ---");
        Map<Integer, Integer> cardIdMapping = new HashMap<>();

        for (int i = 0; i < originalDashcards.length(); i++) {
            JSONObject dashcard = originalDashcards.getJSONObject(i);
            int originalCardId = dashcard.getInt("card_id");
            JSONObject cardDetails = getCardDetails(originalCardId);
            String cardName = cardDetails.getString("name");
            System.out.println("  > Procesando tarjeta original: '" + cardName + "' (ID: " + originalCardId + ")");

            int destinationCardId = findCardByNameInCollection(cardName, targetCollectionId);
            
            if (destinationCardId != -1) {
                System.out.println("    ✅ Tarjeta encontrada en el destino. Reutilizando ID: " + destinationCardId);
            } else {
                destinationCardId = cloneCard(cardDetails, targetCollectionId);
                System.out.println("    ⚠️ Tarjeta no encontrada. Clonada con nuevo ID: " + destinationCardId);
            }
            
            cardIdMapping.put(originalCardId, destinationCardId);
        }
        System.out.println("Mapeo de IDs de tarjetas completado: " + cardIdMapping);

        // 3. Crear el nuevo dashboard
        System.out.println("\n--- Paso 3: Creando el nuevo dashboard en el destino ---");
        JSONObject newDashboard = createNewDashboard(originalDashboard, targetCollectionId, cardIdMapping);
        int newDashboardId = newDashboard.getInt("id");
        System.out.println("✅ Dashboard creado exitosamente. Nuevo ID: " + newDashboardId);
        
        // 4. Mapear los IDs de las dashcards
        System.out.println("\n--- Paso 4: Mapeando los IDs de las dashcards para la actualización ---");
        JSONArray newDashcards = newDashboard.getJSONArray("dashcards");
        Map<Integer, Integer> dashcardIdMapping = new HashMap<>();
        
        if (originalDashcards.length() != newDashcards.length()) {
            System.err.println("❌ ERROR: El número de dashcards originales y nuevas no coincide.");
            System.err.println("Originales: " + originalDashcards.length() + ", Nuevas: " + newDashcards.length());
        }

        for (int i = 0; i < originalDashcards.length(); i++) {
            JSONObject originalDashcard = originalDashcards.getJSONObject(i);
            JSONObject newDashcard = newDashcards.getJSONObject(i);
            int originalDashcardId = originalDashcard.getInt("id");
            int newDashcardId = newDashcard.getInt("id");
            dashcardIdMapping.put(originalDashcardId, newDashcardId);
            System.out.println("  > Mapeo Dashcard: Original ID " + originalDashcardId + " -> Nuevo ID " + newDashcardId);
        }
        System.out.println("Mapeo de IDs de dashcards completado: " + dashcardIdMapping);


        // 5. Actualizar los filtros
        System.out.println("\n--- Paso 5: Actualizando filtros y mapeos en el nuevo dashboard ---");
        updateDashboardCards(newDashboardId, originalDashcards, cardIdMapping, dashcardIdMapping);
        System.out.println("✅ Actualización de filtros completada.");

        return newDashboardId;
    }

    private JSONObject getDashboardInfo(int dashboardId) throws Exception {
        HttpGet request = new HttpGet(baseUrl + "/api/dashboard/" + dashboardId);
        request.setHeader("X-Metabase-Session", sessionToken);
        System.out.println("  GET " + request.getURI());

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            if (response.getStatusLine().getStatusCode() != 200) {
                System.err.println("  ❌ Fallo en GET. Estado: " + response.getStatusLine());
                throw new Exception("Error al obtener dashboard: " + response.getStatusLine());
            }
            HttpEntity entity = response.getEntity();
            String jsonString = EntityUtils.toString(entity);
            return new JSONObject(jsonString);
        }
    }

    private JSONObject getCardDetails(int cardId) throws Exception {
        HttpGet request = new HttpGet(baseUrl + "/api/card/" + cardId);
        request.setHeader("X-Metabase-Session", sessionToken);
        // System.out.println("  GET " + request.getURI());

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            if (response.getStatusLine().getStatusCode() != 200) {
                System.err.println("  ❌ Fallo en GET. Estado: " + response.getStatusLine());
                throw new Exception("Error al obtener detalles de tarjeta: " + response.getStatusLine());
            }
            HttpEntity entity = response.getEntity();
            String jsonString = EntityUtils.toString(entity);
            return new JSONObject(jsonString);
        }
    }

    private int findCardByNameInCollection(String cardName, int collectionId) throws Exception {
        HttpGet request = new HttpGet(baseUrl + "/api/collection/" + collectionId + "/items?model=card");
        request.setHeader("X-Metabase-Session", sessionToken);
        System.out.println("  GET " + request.getURI());

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            if (response.getStatusLine().getStatusCode() != 200) {
                System.err.println("  ❌ Fallo en GET. Estado: " + response.getStatusLine());
                throw new Exception("Error al buscar tarjetas en la colección: " + response.getStatusLine());
            }
            HttpEntity entity = response.getEntity();
            String jsonString = EntityUtils.toString(entity);
            
            // --- CORRECCIÓN AQUÍ ---
            // 1. Convertir la respuesta completa a un JSONObject.
            JSONObject responseJson = new JSONObject(jsonString);
            
            // 2. Extraer el array de tarjetas de la clave "data".
            JSONArray collectionItems = responseJson.getJSONArray("data");
            // --- FIN DE LA CORRECCIÓN ---

            System.out.println("  ✅ Se encontraron " + collectionItems.length() + " elementos en la colección.");

            for (int i = 0; i < collectionItems.length(); i++) {
                JSONObject item = collectionItems.getJSONObject(i);
                if (item.has("name") && item.getString("name").equals(cardName)) {
                    System.out.println("  ✅ Tarjeta '" + cardName + "' encontrada. ID: " + item.getInt("id"));
                    return item.getInt("id");
                }
            }
        }
        System.out.println("  ⚠️ Tarjeta '" + cardName + "' no encontrada en la colección de destino.");
        return -1;
    }

    private int cloneCard(JSONObject cardDetails, int targetCollectionId) throws Exception {
        JSONObject newCard = new JSONObject();
        newCard.put("name", cardDetails.getString("name"));
        newCard.put("description", "Copia automática desde Java");
        newCard.put("collection_id", targetCollectionId);
        newCard.put("display", cardDetails.getString("display"));
        
        if (cardDetails.has("visualization_settings") && !cardDetails.isNull("visualization_settings")) {
            newCard.put("visualization_settings", cardDetails.getJSONObject("visualization_settings"));
        } else {
             newCard.put("visualization_settings", new JSONObject());
        }

        newCard.put("dataset_query", cardDetails.getJSONObject("dataset_query"));

        HttpPost request = new HttpPost(baseUrl + "/api/card");
        request.setHeader("X-Metabase-Session", sessionToken);
        request.setHeader("Content-Type", "application/json");
        request.setEntity(new StringEntity(newCard.toString()));
        System.out.println("  POST " + request.getURI() + " - Creando tarjeta: " + newCard.getString("name"));

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            if (response.getStatusLine().getStatusCode() != 200) {
                String errorBody = EntityUtils.toString(response.getEntity());
                System.err.println("  ❌ Fallo en POST. Código de estado: " + response.getStatusLine() + ". Cuerpo de la respuesta: " + errorBody);
                throw new Exception("Error al clonar tarjeta. Código de estado: " + response.getStatusLine() + ". Cuerpo de la respuesta: " + errorBody);
            }
            HttpEntity entity = response.getEntity();
            String jsonString = EntityUtils.toString(entity);
            JSONObject responseJson = new JSONObject(jsonString);
            return responseJson.getInt("id");
        }
    }

    private JSONObject createNewDashboard(JSONObject originalDashboard, int targetCollectionId, Map<Integer, Integer> cardIdMapping) throws Exception {
        JSONObject newDashboard = new JSONObject();
        newDashboard.put("name", originalDashboard.getString("name") + " - Copia");
        newDashboard.put("description", "Copia automática desde Java");
        newDashboard.put("collection_id", targetCollectionId);
        
        if (originalDashboard.has("parameters") && !originalDashboard.isNull("parameters")) {
            newDashboard.put("parameters", originalDashboard.getJSONArray("parameters"));
        } else {
            newDashboard.put("parameters", new JSONArray());
        }
        
        if (originalDashboard.has("auto_apply_filters") && !originalDashboard.isNull("auto_apply_filters")) {
            newDashboard.put("auto_apply_filters", originalDashboard.getBoolean("auto_apply_filters"));
        } else {
            newDashboard.put("auto_apply_filters", false);
        }

//        
        JSONArray originalDashcards = originalDashboard.getJSONArray("dashcards");
        JSONArray orderedCards = new JSONArray();

        for (int i = 0; i < originalDashcards.length(); i++) {
            JSONObject originalCard = originalDashcards.getJSONObject(i);
            JSONObject orderedCard = new JSONObject();
            
            int originalCardId = originalCard.getInt("card_id");
            if (cardIdMapping.containsKey(originalCardId)) {
                orderedCard.put("card_id", cardIdMapping.get(originalCardId));
            } else {
                logger.warn("El ID de tarjeta original " + originalCardId + " no se encontró en el mapeo.");
                continue;
            }
            
            orderedCard.put("size_x", originalCard.getInt("size_x"));
            orderedCard.put("size_y", originalCard.getInt("size_y"));
            orderedCard.put("row", originalCard.getInt("row"));
            orderedCard.put("col", originalCard.getInt("col"));

            if (originalCard.has("visualization_settings") && !originalCard.isNull("visualization_settings")) {
                orderedCard.put("visualization_settings", originalCard.getJSONObject("visualization_settings"));
            } else {
                 orderedCard.put("visualization_settings", new JSONObject());
            }

            orderedCards.put(orderedCard);
        }

        newDashboard.put("ordered_cards", orderedCards);

        HttpPost request = new HttpPost(baseUrl + "/api/dashboard");
        request.setHeader("X-Metabase-Session", sessionToken);
        request.setHeader("Content-Type", "application/json");
        request.setEntity(new StringEntity(newDashboard.toString()));
        System.out.println("  POST " + request.getURI() + " - Creando dashboard con " + orderedCards.length() + " tarjetas.");
        System.out.println("  Payload para POST: " + newDashboard.toString());


        try (CloseableHttpResponse response = httpClient.execute(request)) {
            if (response.getStatusLine().getStatusCode() != 200) {
                String errorBody = EntityUtils.toString(response.getEntity());
                System.err.println("  ❌ Fallo en POST. Código de estado: " + response.getStatusLine() + ". Cuerpo de la respuesta: " + errorBody);
                throw new Exception("Error al crear dashboard. Código de estado: " + response.getStatusLine() + ". Cuerpo de la respuesta: " + errorBody);
            }
            HttpEntity entity = response.getEntity();
            String jsonString = EntityUtils.toString(entity);
            System.out.println("  ✅ Respuesta exitosa del POST. JSON: " + jsonString);
            return new JSONObject(jsonString);
        }
    }

    private void updateDashboardCards(int dashboardId, JSONArray originalDashcards, Map<Integer, Integer> cardIdMapping, Map<Integer, Integer> dashcardIdMapping) throws Exception {
        JSONArray cardsToUpdate = new JSONArray();

        for (int i = 0; i < originalDashcards.length(); i++) {
            JSONObject originalCard = originalDashcards.getJSONObject(i);
            JSONObject cardUpdate = new JSONObject();
            
            int originalDashcardId = originalCard.getInt("id");
            if (dashcardIdMapping.containsKey(originalDashcardId)) {
                cardUpdate.put("id", dashcardIdMapping.get(originalDashcardId));
            } else {
                logger.warn("El ID de la dashcard original " + originalDashcardId + " no se encontró en el mapeo.");
                continue;
            }

            int originalCardId = originalCard.getInt("card_id");
            if (cardIdMapping.containsKey(originalCardId)) {
                cardUpdate.put("card_id", cardIdMapping.get(originalCardId));
            } else {
                logger.warn("El ID de tarjeta original " + originalCardId + " no se encontró en el mapeo.");
                continue;
            }

            cardUpdate.put("row", originalCard.getInt("row"));
            cardUpdate.put("col", originalCard.getInt("col"));
            cardUpdate.put("size_x", originalCard.getInt("size_x"));
            cardUpdate.put("size_y", originalCard.getInt("size_y"));

            if (originalCard.has("parameter_mappings") && !originalCard.isNull("parameter_mappings")) {
                JSONArray parameterMappings = originalCard.getJSONArray("parameter_mappings");
                JSONArray newMappings = new JSONArray();
                for (int j = 0; j < parameterMappings.length(); j++) {
                    JSONObject mapping = parameterMappings.getJSONObject(j);
                    JSONObject newMapping = new JSONObject();
                    newMapping.put("parameter_id", mapping.getString("parameter_id"));
                    
                    int originalMappingCardId = mapping.getInt("card_id");
                    if (cardIdMapping.containsKey(originalMappingCardId)) {
                        newMapping.put("card_id", cardIdMapping.get(originalMappingCardId));
                    } else {
                        logger.warn("El ID de tarjeta " + originalMappingCardId + " en el mapeo de parámetros no se encontró.");
                        continue;
                    }
                    
                    newMapping.put("target", mapping.getJSONArray("target"));
                    newMappings.put(newMapping);
                }
                cardUpdate.put("parameter_mappings", newMappings);
            }

            if (originalCard.has("visualization_settings") && !originalCard.isNull("visualization_settings")) {
                cardUpdate.put("visualization_settings", originalCard.getJSONObject("visualization_settings"));
            } else {
                cardUpdate.put("visualization_settings", new JSONObject());
            }

            cardsToUpdate.put(cardUpdate);
        }

        JSONObject payload = new JSONObject();
        payload.put("cards", cardsToUpdate);

        HttpPut request = new HttpPut(baseUrl + "/api/dashboard/" + dashboardId + "/cards");
        request.setHeader("X-Metabase-Session", sessionToken);
        request.setHeader("Content-Type", "application/json");
        request.setEntity(new StringEntity(payload.toString()));
        System.out.println("  PUT " + request.getURI() + " - Actualizando " + cardsToUpdate.length() + " tarjetas con filtros.");
        System.out.println("  Payload para PUT: " + payload.toString());

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            if (response.getStatusLine().getStatusCode() != 200) {
                String errorBody = EntityUtils.toString(response.getEntity());
                System.err.println("  ❌ Fallo en PUT. Código de estado: " + response.getStatusLine() + ". Cuerpo de la respuesta: " + errorBody);
                throw new Exception("Error al actualizar tarjetas del dashboard. Código de estado: " + response.getStatusLine() + ". Cuerpo de la respuesta: " + errorBody);
            }
            System.out.println("  ✅ Actualización exitosa del PUT.");
        }
    }
}

