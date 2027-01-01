// Gerado por tools/api-types a partir de api/. Não edite à mão.

export interface paths {
    "/api/internal/events": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Vitrine
         * @description Eventos publicados, da data mais próxima para a mais distante. Não exige sessão.
         */
        get: operations["listShowcase"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/internal/organizer/events": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Listar os próprios eventos
         * @description Em qualquer situação, da data mais próxima para a mais distante.
         */
        get: operations["listOwnEvents"];
        put?: never;
        /**
         * Criar evento
         * @description Cria sempre um rascunho.
         */
        post: operations["createEvent"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/internal/organizer/events/{eventId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: components["parameters"]["EventId"];
            };
            cookie?: never;
        };
        /** Consultar um evento próprio */
        get: operations["getOwnEvent"];
        /**
         * Editar evento
         * @description Troca os cinco dados. A situação não muda.
         */
        put: operations["editEvent"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/internal/organizer/events/{eventId}/publication": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: components["parameters"]["EventId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Publicar evento
         * @description Publicar de novo um evento publicado não muda nada.
         */
        post: operations["publishEvent"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/internal/organizer/events/{eventId}/cancellation": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: components["parameters"]["EventId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Cancelar evento
         * @description Só vale para evento publicado e não tem volta. Quando a resposta sai, os ingressos confirmados já estão estornados e os pendentes, cancelados.
         */
        post: operations["cancelEvent"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
}
export type webhooks = Record<string, never>;
export interface components {
    schemas: {
        /** @enum {string} */
        EventStatus: "DRAFT" | "PUBLISHED" | "CANCELLED";
        ShowcaseEvent: {
            /** Format: uuid */
            id: string;
            name: string;
            /**
             * Format: date-time
             * @description no horário de São Paulo
             */
            startsAt: string;
            venue: string;
            /** Format: int64 */
            priceCents: number;
            availableSeats: number;
        };
        EventSummary: {
            /** Format: uuid */
            id: string;
            name: string;
            /**
             * Format: date-time
             * @description no horário de São Paulo
             */
            startsAt: string;
            status: components["schemas"]["EventStatus"];
        };
        Event: {
            /** Format: uuid */
            id: string;
            name: string;
            /**
             * Format: date-time
             * @description no horário de São Paulo
             */
            startsAt: string;
            venue: string;
            capacity: number;
            /** Format: int64 */
            priceCents: number;
            status: components["schemas"]["EventStatus"];
        };
        EventDetails: {
            name: string;
            /** @description AAAA-MM-DDTHH:mm, sem fuso, no horário de São Paulo; depois do momento atual */
            startsAt: string;
            venue: string;
            /** @description não pode ser menor que as vagas ocupadas */
            capacity: number;
            /** Format: int64 */
            priceCents: number;
        };
        Error: {
            error: string;
            /** @description só aparece em invalid_request */
            fields?: components["schemas"]["FieldError"][];
        };
        FieldError: {
            field: string;
            /** @enum {string} */
            code: "required" | "malformed" | "too_long" | "not_in_future" | "too_small" | "too_large" | "below_occupied";
        };
    };
    responses: {
        /** @description o evento, como ficou */
        Event: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["Event"];
            };
        };
        /** @description unauthenticated */
        Unauthenticated: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["Error"];
            };
        };
        /** @description forbidden; papel sem permissão, ou token CSRF ausente ou inválido */
        Forbidden: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["Error"];
            };
        };
        /** @description event_not_found; inexistente, de outro organizador ou com identificador mal formado, sem distinção */
        EventNotFound: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["Error"];
            };
        };
        /** @description event_cancelled */
        EventCancelled: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["Error"];
            };
        };
        /** @description event_not_published, em rascunho, ou event_cancelled, já cancelado; nada muda */
        CancellationRefused: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["Error"];
            };
        };
        /** @description invalid_request, com os campos inválidos em fields; nada é gravado */
        InvalidRequest: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["Error"];
            };
        };
    };
    parameters: {
        /** @description identificador mal formado responde como evento inexistente */
        EventId: string;
    };
    requestBodies: {
        EventDetails: {
            content: {
                "application/json": components["schemas"]["EventDetails"];
            };
        };
    };
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    listShowcase: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description eventos à venda */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ShowcaseEvent"][];
                };
            };
        };
    };
    listOwnEvents: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description eventos do organizador da sessão */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["EventSummary"][];
                };
            };
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
        };
    };
    createEvent: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: components["requestBodies"]["EventDetails"];
        responses: {
            201: components["responses"]["Event"];
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
            422: components["responses"]["InvalidRequest"];
        };
    };
    getOwnEvent: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: components["parameters"]["EventId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["Event"];
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["EventNotFound"];
        };
    };
    editEvent: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: components["parameters"]["EventId"];
            };
            cookie?: never;
        };
        requestBody: components["requestBodies"]["EventDetails"];
        responses: {
            200: components["responses"]["Event"];
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["EventNotFound"];
            409: components["responses"]["EventCancelled"];
            422: components["responses"]["InvalidRequest"];
        };
    };
    publishEvent: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: components["parameters"]["EventId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["Event"];
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["EventNotFound"];
            409: components["responses"]["EventCancelled"];
        };
    };
    cancelEvent: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: components["parameters"]["EventId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["Event"];
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["EventNotFound"];
            409: components["responses"]["CancellationRefused"];
        };
    };
}
