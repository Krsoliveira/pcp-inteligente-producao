# ADR-0048: PDF gerado no navegador com jsPDF e fonte incorporada

- **Status**: Aceito
- **Data**: 2026-12-24
- **Complementa**: [ADR-0023](0023-relatorios-consumo-de-ordens.md)
- **Issue**: [#338](https://github.com/Krsoliveira/pcp-inteligente-producao/issues/338), com a spec da exportação em PDF

## Contexto

O consumo de ordens e o estoque precisam sair em PDF, com as colunas que a pessoa escolher. O navegador já reúne todas as
linhas para o CSV, até 5.000. A política de segurança de conteúdo proíbe `eval` e recursos de outros sites.

## Decisão

O PDF é montado no navegador com **jsPDF** e **jspdf-autotable**, e a fonte **Roboto** vai dentro do arquivo.

- **Fonte incorporada:** com as fontes padrão do PDF, o jsPDF troca símbolos sem avisar (`≥ 10` sai como `"e 10`). Com a
  Roboto, saem certos.
- **Caractere que a Roboto não tem:** o jsPDF o omite em silêncio. Antes de escrever, a aplicação o troca por `?`, para a
  falta ficar visível.
- **Carga sob demanda:** biblioteca e fonte ficam em um arquivo próprio, baixado só ao gerar o primeiro PDF.
- **Testes:** o `pdfjs-dist`, só de desenvolvimento, lê o PDF gerado e confere o texto. O leitor é independente de quem gera.

## Alternativas consideradas

| Alternativa | Por que foi descartada |
|---|---|
| Gerar no servidor | Exige API e dependência novas no backend para dados que o navegador já tem, e ocupa o servidor |
| Imprimir a tela pelo navegador | O número de página, o cabeçalho repetido e o arquivo final dependem do navegador e da pessoa |
| pdfmake | 777 KB comprimidos, com as fontes, contra cerca de 370 KB, no mesmo tempo |
| @react-pdf/renderer | Passou de 35 s com 5.000 linhas; o jsPDF levou cerca de 4 s |

## Consequências

- **Positivas:** nenhuma mudança na API, nas permissões ou na política de segurança.
- **Negativas:** a página fica ocupada enquanto monta o arquivo, por alguns segundos no limite de linhas. O primeiro PDF
  baixa cerca de 370 KB.
- **Dependências:** o jsPDF traz pacotes opcionais (`html2canvas`, `canvg`, `dompurify`) que a aplicação não usa e o
  navegador não baixa. Eles entram na auditoria e na SBOM, e um alerta neles pode aparecer.
- **Rollback:** reverter o PR. Não há dado gravado.
