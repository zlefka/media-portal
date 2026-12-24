package ru.mediaportal.common.error;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

@Configuration(proxyBeanMethods = false)
class OpenApiErrorConfiguration {

    private static final String INVALID_BODY = "InvalidRequestBody";
    private static final String INVALID_ID = "InvalidResourceId";
    private static final String INVALID_UPDATE = "InvalidResourceUpdate";
    private static final String NOT_FOUND = "ResourceNotFound";

    @Bean
    OpenApiCustomizer documentApiErrors() {
        return openApi -> {
            openApi.getComponents()
                    .addSchemas("ApiProblem", problemSchema())
                    .addResponses(INVALID_BODY, response("Тело запроса не прошло валидацию или не читается как JSON.",
                            bodyExamples()))
                    .addResponses(INVALID_ID, response("Идентификатор должен быть положительным целым числом.",
                            addIdExamples(problemMediaType())))
                    .addResponses(INVALID_UPDATE, response("Некорректный идентификатор или тело запроса.",
                            addIdExamples(bodyExamples())))
                    .addResponses(NOT_FOUND, response("Запись с указанным идентификатором отсутствует.",
                            problemMediaType().addExamples("missingResource", new Example().value(problem(
                                    HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "Video 42 was not found")))));

            for (String resource : List.of("articles", "videos", "podcasts")) {
                String path = "/api/v1/" + resource;
                var collection = openApi.getPaths().get(path);
                if (collection != null) {
                    addResponse(collection.getPost(), "400", INVALID_BODY);
                }
                var item = openApi.getPaths().get(path + "/{id}");
                if (item != null) {
                    addResponse(item.getGet(), "400", INVALID_ID);
                    addResponse(item.getPut(), "400", INVALID_UPDATE);
                    addResponse(item.getDelete(), "400", INVALID_ID);
                    addResponse(item.getGet(), "404", NOT_FOUND);
                    addResponse(item.getPut(), "404", NOT_FOUND);
                    addResponse(item.getDelete(), "404", NOT_FOUND);
                }
            }
        };
    }

    private static void addResponse(Operation operation, String status, String component) {
        if (operation != null) {
            operation.getResponses().addApiResponse(status, new ApiResponse().$ref("#/components/responses/" + component));
        }
    }

    private static ObjectSchema problemSchema() {
        var fieldError = new ObjectSchema();
        fieldError.addProperty("field", new StringSchema());
        fieldError.addProperty("message", new StringSchema());
        fieldError.setRequired(List.of("field", "message"));

        var problem = new ObjectSchema();
        problem.addProperty("title", new StringSchema());
        problem.addProperty("status", new IntegerSchema());
        problem.addProperty("detail", new StringSchema());
        problem.addProperty("code", new StringSchema().description("Машиночитаемый код ошибки"));
        problem.addProperty("errors", new ArraySchema()
                .items(fieldError).description("Ошибки полей при VALIDATION_FAILED"));
        problem.setRequired(List.of("title", "status", "detail", "code"));
        return problem;
    }

    private static ApiResponse response(String description, MediaType mediaType) {
        return new ApiResponse().description(description)
                .content(new Content().addMediaType(APPLICATION_PROBLEM_JSON_VALUE, mediaType));
    }

    private static MediaType problemMediaType() {
        return new MediaType().schema(new Schema<>().$ref("#/components/schemas/ApiProblem"));
    }

    private static MediaType bodyExamples() {
        return problemMediaType()
                .addExamples("invalidField", validationExample("durationSec"))
                .addExamples("invalidJson", new Example().value(problem(
                        HttpStatus.BAD_REQUEST, "INVALID_JSON", "Request body must match the expected JSON format")));
    }

    private static MediaType addIdExamples(MediaType mediaType) {
        return mediaType
                .addExamples("nonPositiveId", validationExample("id"))
                .addExamples("invalidIdType", new Example().value(problem(
                        HttpStatus.BAD_REQUEST, "HTTP_400", "Failed to convert 'id' with value: 'abc'")));
    }

    private static Example validationExample(String field) {
        Map<String, Object> body = problem(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "One or more fields are invalid");
        body.put("errors", List.of(Map.of("field", field, "message", "must be greater than 0")));
        return new Example().value(body);
    }

    private static Map<String, Object> problem(HttpStatus status, String code, String detail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", status.getReasonPhrase());
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("code", code);
        return body;
    }
}
