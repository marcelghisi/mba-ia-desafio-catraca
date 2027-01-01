// Gerado por tools/api-types a partir de api/. Não edite à mão.

export interface paths {
    "/api/internal/events/{eventId}/purchases": {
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
         * Comprar um ingresso
         * @description Só para participantes. Responde sem esperar o gateway: o ingresso nasce sempre PENDING e muda de status quando a resposta do gateway chega.
         */
        post: operations["purchaseTicket"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/internal/tickets": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Meus ingressos
         * @description Só os ingressos da conta da sessão, da compra mais recente para a mais antiga.
         */
        get: operations["listOwnTickets"];
        put?: never;
        post?: never;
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
        Purchase: {
            /** @description exatamente 16 dígitos; nunca é gravado */
            cardNumber: string;
        };
        /** @enum {string} */
        TicketStatus: "PENDING" | "CONFIRMED" | "DECLINED" | "CANCELLED" | "REFUNDED";
        Ticket: {
            /** Format: uuid */
            id: string;
            eventName: string;
            status: components["schemas"]["TicketStatus"];
            code: string;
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
    responses: {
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
    };
    parameters: never;
    requestBodies: never;
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    purchaseTicket: {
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
                "application/json": components["schemas"]["Purchase"];
            };
        };
        responses: {
            /** @description o ingresso criado */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Ticket"];
                };
            };
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
            /** @description event_not_available; inexistente, em rascunho, cancelado ou com identificador mal formado, sem distinção */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Error"];
                };
            };
            /** @description sold_out */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Error"];
                };
            };
            /** @description invalid_request, com cardNumber em fields; nada é gravado */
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
    listOwnTickets: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description ingressos do participante */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Ticket"][];
                };
            };
            401: components["responses"]["Unauthenticated"];
            403: components["responses"]["Forbidden"];
        };
    };
}
