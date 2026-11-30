# call/
`CallManager` e a máquina de estados da chamada (`docs/03-fluxo-chamada.md`). Expõe `StateFlow<CallState>`. Garante uma chamada por vez e a liberação de recursos ao encerrar.
