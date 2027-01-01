// Gerado por tools/api-types a partir de api/. Não edite à mão.

export interface paths {
    "/api/internal/organizer/events/{eventId}/dashboard": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: string;
            };
            cookie?: never;
        };
        /**
         * Consultar o painel do evento
         * @description Só para o organizador dono do evento, em qualquer situação do evento, inclusive rascunho.
         */
        get: operations["getEventDashboard"];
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
        Dashboard: {
            /**
             * Format: int64
             * @description ingressos confirmados, com ou sem check-in
             */
            confirmed: number;
            /**
             * Format: int64
             * @description ingressos pendentes
             */
            pending: number;
            /**
             * Format: int64
             * @description ingressos confirmados que já passaram pelo check-in
             */
            checkIns: number;
            /** @description lotação menos pendentes e confirmados; zero em evento cancelado */
            availableSeats: number;
            /**
             * Format: int64
             * @description soma do valor pago pelos ingressos confirmados, em centavos
             */
            revenueCents: number;
            /**
             * Format: int64
             * @description ingressos estornados, com ou sem check-in
             */
            refunded: number;
        };
        Error: {
            error: string;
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
    getEventDashboard: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description identificador mal formado responde como evento inexistente */
                eventId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description os números do evento, todos do mesmo instante */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Dashboard"];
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
            /** @description forbidden; papel sem permissão */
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
        };
    };
}
