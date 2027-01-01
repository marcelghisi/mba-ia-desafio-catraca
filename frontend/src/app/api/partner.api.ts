// Gerado por tools/api-types a partir de api/. Não edite à mão.

export interface paths {
    "/api/partner/events": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eventos à venda
         * @description Publicados e não cancelados, da data mais próxima para a mais distante.
         */
        get: operations["listEventsOnSale"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/partner/events/{eventId}/purchases": {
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
         * @description Responde sem esperar o gateway: o ingresso nasce sempre pending. Ele não é vinculado a nenhuma conta, mesmo que o e-mail seja o de uma.
         */
        post: operations["purchaseAsPartner"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/partner/tickets/{ticketId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como ingresso inexistente */
                ticketId: string;
            };
            cookie?: never;
        };
        /**
         * Consultar um ingresso
         * @description De qualquer canal de venda.
         */
        get: operations["findTicket"];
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
        EventOnSale: {
            id: string;
            name: string;
            /**
             * Format: date-time
             * @description no horário de São Paulo
             */
            startsAt: string;
            /** Format: int64 */
            priceCents: number;
            /** @description lotação menos pendentes e confirmados */
            availableSeats: number;
        };
        /** @description campos a mais são ignorados */
        PartnerPurchase: {
            buyerEmail: string;
            /** @description exatamente 16 dígitos; nunca é gravado */
            cardNumber: string;
        };
        PurchasedTicket: {
            ticketId: string;
            code: string;
            /** @enum {string} */
            status: "pending";
        };
        TicketState: {
            ticketId: string;
            code: string;
            eventId: string;
            /** @enum {string} */
            status: "pending" | "confirmed" | "declined" | "cancelled" | "refunded";
            checkedIn: boolean;
        };
        Error: {
            error: string;
        };
    };
    responses: {
        /** @description unauthorized; chave ausente ou inválida, antes de qualquer outra verificação */
        Unauthorized: {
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
    listEventsOnSale: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description eventos à venda; sem nenhum, lista vazia */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["EventOnSale"][];
                };
            };
            401: components["responses"]["Unauthorized"];
        };
    };
    purchaseAsPartner: {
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
                "application/json": components["schemas"]["PartnerPurchase"];
            };
        };
        responses: {
            /** @description o ingresso criado */
            202: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PurchasedTicket"];
                };
            };
            401: components["responses"]["Unauthorized"];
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
            /** @description invalid_request; campo faltando ou inválido, ou corpo que não é um objeto JSON; nada é gravado */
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
    findTicket: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como ingresso inexistente */
                ticketId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description o ingresso */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TicketState"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description ticket_not_found */
            404: {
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
