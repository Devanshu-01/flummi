package de.otto.flummi;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.otto.flummi.request.*;
import de.otto.flummi.util.HttpClientWrapper;
import de.otto.flummi.util.HttpResponseValidator;
import org.asynchttpclient.Response;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.stream.Stream;

import static de.otto.flummi.request.GsonHelper.object;
import static de.otto.flummi.request.RequestConstants.APPL_JSON;
import static de.otto.flummi.request.RequestConstants.CONTENT_TYPE;
import static de.otto.flummi.util.HttpConstants.HTTP_OK;
import static de.otto.flummi.util.HttpConstants.HTTP_REDIRECT_THRESHOLD;
import static java.util.stream.Collectors.toList;

public class IndicesAdminClient {

    private HttpClientWrapper httpClient;
    private Gson gson = new Gson();
    private HttpResponseValidator responseValidator;

    public IndicesAdminClient(HttpClientWrapper httpClient) {
        this.httpClient = httpClient;
        this.responseValidator = new HttpResponseValidator(gson);
    }

    public CreateIndexRequestBuilder prepareCreate(String indexName) {
        return new CreateIndexRequestBuilder(httpClient, indexName);
    }

    public IndicesExistsRequestBuilder prepareExists(String indexName) {
        return new IndicesExistsRequestBuilder(httpClient, indexName);
    }

    public DeleteIndexRequestBuilder prepareDelete(Stream<String> indexNameSupplier) {
        return new DeleteIndexRequestBuilder(httpClient, indexNameSupplier);
    }

    public DeleteIndexRequestBuilder prepareDelete(String... indexNames) {
        return new DeleteIndexRequestBuilder(httpClient, Stream.of(indexNames));
    }

    public RefreshRequestBuilder prepareRefresh(String indexName) {
        return new RefreshRequestBuilder(httpClient, indexName);
    }

    public ForceMergeRequestBuilder forceMerge(String indexName) {
        return new ForceMergeRequestBuilder(httpClient, indexName);
    }

    public UpdateIndexSettingsRequestBuilder prepareUpdateSettings(String indexName) {
        return new UpdateIndexSettingsRequestBuilder(httpClient, indexName);
    }

    public JsonObject getIndexSettings() {
        try {
            Response response = httpClient.prepareGet("/_all/_settings")
                    .addHeader(CONTENT_TYPE, APPL_JSON)
                    .execute().get();
            return responseValidator.validateAndParseResponse(response);
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException(e);
        }
    }

    public JsonObject getIndexMapping(String indexName) {
        try {
            Response response = httpClient.prepareGet("/" + indexName + "/_mapping")
                    .addHeader(CONTENT_TYPE, APPL_JSON)
                    .execute().get();
            return responseValidator.validateAndParseResponse(response);
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException(e);
        }
    }

    public List<String> getAllIndexNames() {
        try {
            Response response = httpClient.prepareGet("/_all")
                    .addHeader(CONTENT_TYPE, APPL_JSON)
                    .execute().get();
            JsonObject responseObject = responseValidator.validateAndParseResponse(response);

            return responseObject.entrySet().stream()
                    .map(Map.Entry::getKey)
                    .collect(toList());
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException(e);
        }
    }

    public Optional<String> getIndexNameForAlias(String aliasName) {
        try {
            Response response = httpClient.prepareGet("/_aliases")
                    .addHeader(CONTENT_TYPE, APPL_JSON)
                    .execute().get();
            JsonObject allAliases = responseValidator.validateAndParseResponse(response);

            return allAliases.entrySet().stream()
                    .filter(entry -> hasAlias(entry, aliasName))
                    .map(Map.Entry::getKey)
                    .findFirst();
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Checks if an index entry has the specified alias
     * @param entry Index entry from Elasticsearch response
     * @param aliasName Alias name to check
     * @return true if the entry has the alias
     */
    private boolean hasAlias(Map.Entry<String, JsonElement> entry, String aliasName) {
        JsonElement value = entry.getValue();
        if (value == null || !value.isJsonObject()) {
            return false;
        }
        JsonObject indexObject = value.getAsJsonObject();
        JsonElement aliasesElement = indexObject.get("aliases");
        if (aliasesElement == null || !aliasesElement.isJsonObject()) {
            return false;
        }
        return aliasesElement.getAsJsonObject().has(aliasName);
    }

    public void pointAliasToCurrentIndex(String aliasName, String indexName) {
        try {
            JsonArray actions = new JsonArray();
            actions.add(object("remove", object("index", "*", "alias", aliasName)));
            actions.add(object("add", object("index", indexName, "alias", aliasName)));
            JsonObject jsonObject = object("actions", actions);

            Response response = httpClient
                    .preparePost("/_aliases")
                    .addHeader(CONTENT_TYPE, APPL_JSON)
                    .setBody(gson.toJson(jsonObject))
                    .execute().get();

            if (response.getStatusCode() >= HTTP_REDIRECT_THRESHOLD) {
                throw HttpServerErrorException.fromResponse(response);
            }

            JsonObject responseObject = gson.fromJson(response.getResponseBody(), JsonObject.class);
            if (!responseObject.has("acknowledged")) {
                throw new InvalidElasticsearchResponseException("Response does not contain field 'acknowledged': " + responseObject);
            } else {
                if (!responseObject.get("acknowledged").getAsBoolean()) {
                    throw new RuntimeException("Pointing product alias to current index not acknowledged");
                }
            }
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException(e);
        }
    }

    public boolean aliasExists(String aliasName) {
        try {
            Response response = httpClient.prepareGet("/_aliases")
                    .addHeader(CONTENT_TYPE, APPL_JSON)
                    .execute().get();
            JsonObject allAliases = responseValidator.validateAndParseResponse(response);

            return allAliases.entrySet().stream()
                    .filter(entry -> hasAlias(entry, aliasName))
                    .count() > 0;
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException(e);
        }
    }
}