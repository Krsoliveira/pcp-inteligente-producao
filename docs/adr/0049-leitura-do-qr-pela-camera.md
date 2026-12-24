# ADR-0049: Leitura do QR da etiqueta pela câmera, com @zxing/library

- **Status**: Aceito
- **Data**: 2026-12-24
- **Complementa**: [ADR-0028](0028-etiqueta-do-lote-com-qr-code.md) e [ADR-0033](0033-deploy-railway-pro-com-nginx.md)
- **Issue**: [#233](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/233)

## Contexto

A etiqueta do lote tem um QR code com o endereço da tela dele. Ler com o aplicativo de câmera do celular funciona, mas
obriga a sair do sistema. Os cabeçalhos de segurança bloqueavam a câmera para qualquer página.

## Decisão

O botão **Ler QR**, nas telas de estoque e de pesquisa de lotes, abre a câmera e vai direto ao lote.

- **Biblioteca:** `@zxing/library`, só com as peças que leem QR code (cerca de 26 KB comprimidos, contra 121 KB do
  pacote inteiro). O arquivo é baixado apenas ao abrir a câmera.
- **Câmera liberada só para a própria aplicação:** o Nginx passa de `camera=()` para `camera=(self)`. Microfone,
  localização e pagamento continuam bloqueados, e as respostas da API não mudam.
- **O QR lido não é confiável:** só vale um endereço deste site no formato `/lotes/<id>`. O sistema navega pelo id, e
  nunca abre o endereço lido. Qualquer outro QR mostra um aviso.
- **Imagem no aparelho:** cada quadro é lido no navegador e descartado. Nada é gravado nem enviado. A câmera é
  desligada ao fechar a janela.
- **Sem câmera ou sem permissão:** a janela explica o motivo e aceita o número do lote digitado.

## Alternativas consideradas

Comparação com uma etiqueta do sistema em 21 situações simuladas (inclinação, giro, distância, sombra, desfoque e
ruído), 5 imagens cada:

| Alternativa | Leituras certas | Por que foi descartada |
|---|---|---|
| **@zxing/library** (escolhida) | 86 de 105 | — |
| qr | 61 de 105 | Não lê a etiqueta inclinada 25° a 45° em algumas direções, comum com a câmera na mão |
| jsQR | 95 de 105 | Lê mais, porém está sem versão nova desde 2021 |
| `BarcodeDetector` do navegador | Não medido | Não existe em todos os navegadores; exigiria uma biblioteca de reserva |

## Consequências

- **Positivas:** o lote abre sem sair do sistema e sem instalar aplicativo.
- **Negativas:** a biblioteca falha com imagem muito granulada e com cerca de 45° para os lados; basta ajustar o ângulo,
  porque há várias leituras por segundo. A câmera exige HTTPS, fora do `localhost`.
- **Etiqueta de outro ambiente:** a impressa no staging não abre em produção, porque o endereço é outro. Aparece o aviso.
- **Rollback:** reverter o PR. Não há dado gravado, e as etiquetas continuam iguais.
