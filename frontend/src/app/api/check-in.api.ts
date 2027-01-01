// Gerado por tools/api-types a partir de api/. Não edite à mão.

export interface paths {
    "/api/internal/organizer/events/{eventId}/check-ins": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Fazer o check-in de um ingresso
         * @description Só para o organizador dono do evento. As cinco situações respondem 200; a entrada só foi liberada quando result é ADMITTED.
         */
        post: operations["checkInTicket"];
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
        CheckIn: {
            /** @description código do ingresso; espaços nas pontas são descartados, e minúscula vale como maiúscula */
            code: string;
        };
        /**
         * @description a primeira situação verdadeira, na ordem da lista
         * @enum {string}
         */
        CheckInResult: "INVALID_TICKET" | "EVENT_CANCELLED" | "NOT_CONFIRMED" | "ALREADY_USED" | "ADMITTED";
        CheckInOutcome: {
            result: components["schemas"]["CheckInResult"];
        };
        Error: {
            error: string;
            /** @description só aparece em invalid_request */
            fields?: components["schemas"]["FieldError"][];
        };
        FieldError: {
            field: string;
            /** @enum {string} */
            code: "required" | "malformed";
        };
    };
    responses: never;
    parameters: never;
    requestBodies: never;
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    checkInTicket: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CheckIn"];
            };
        };
        responses: {
            /** @description a situação do código informado */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["CheckInOutcome"];
                };
            };
            /** @description unauthenticated */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Error"];
                };
            };
            /** @description forbidden; papel sem permissão, ou token CSRF ausente ou inválido */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Error"];
                };
            };
            /** @description event_not_found; inexistente, de outro organizador ou com identificador mal formado, sem distinção */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Error"];
                };
            };
            /** @description invalid_request, com code em fields; nada é marcado */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Error"];
                };
            };
        };
    };
}
