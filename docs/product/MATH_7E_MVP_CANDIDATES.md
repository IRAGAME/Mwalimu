# Mathématiques 7e — candidates pour le MVP

**Date :** 9 novembre 2026  
**Source analysée :** guide pédagogique de l'enseignant, BEPES 2015, 331 pages, 41 leçons.  
**But :** choisir l'unique leçon de mathématiques du MVP, avant validation par le porteur produit.

## 1. Contrainte principale

L'application est aujourd'hui **audio-first** : l'enseignant parle, les sous-titres affichent le texte, et le quiz est textuel. Elle ne dessine pas encore de figures géométriques ni de graphiques.

Pour un premier MVP mathématique, il est donc plus prudent de choisir une leçon qui tient dans :

- du texte, des nombres et des tableaux simples ;
- des explications orales courtes ;
- des QCM à correction locale ;
- peu ou pas de figures à reproduire.

Les leçons de géométrie avec compas, équerre, rapporteur ou figures complexes demanderont un travail d'interface supplémentaire. Elles ne sont pas exclues, mais elles sont moins adaptées au premier jet.

## 2. Candidates

| Leçon | Pages | Domaine | Pourquoi la proposer | Limites pour le MVP |
|---|---:|---|---|---|
| **1. Nombres décimaux, fractions décimales et écriture** | 10-18 | Numération | Socle de la 7e : valeur de position, lecture, écriture, décomposition. Prépare la monnaie, les mesures, les fractions et les pourcentages. Très compatible avec le texte et les QCM. | Leçon dense et language-heavy ; peu concrète si on reste abstrait. |
| **5. La monnaie** | 41-45 | Numération appliquée | Très concrète et locale : francs burundais, billets, opérations, problèmes de la vie quotidienne. Motive l'élève et donne du sens aux décimaux. | Les exemples du guide utilisent euros et dollars ; il faudra les adapter au BIF. Les taux de change vieillissent vite. |
| **14. Multiples et diviseurs** | 133-141 | Arithmétique | Cœur du programme : multiples, diviseurs, critères de divisibilité, nombres premiers. Prépare la simplification des fractions et le PGCD/PPCM. Entièrement textuel et facile à corriger. | Très procédural et parfois aride ; peu de contexte réel. |
| **16. Fractions et opérations** | 151-158 | Fractions | Contenu central de la 7e : sens de la fraction, équivalence, simplification, comparaison, addition, soustraction, multiplication, division. Prépare la proportionnalité et l'algèbre. | Très dense : 10 activités et plusieurs règles. Il faudrait réduire à un objectif court pour le MVP. |
| **24. Proportionnalité et pourcentage** | 217-223 | Proportionnalité | Très utile dans la vie : réductions, augmentations, TVA, comparaison de quantités. Peut utiliser des commerces et des prix burundais. Bon support de QCM. | Plus avancée ; suppose les fractions et la proportionnalité. Beaucoup de calculs et de tableaux. |
| **34. Aire et périmètre** | 289-292 | Géométrie et mesures | Notion conceptuelle forte : distinguer aire et périmètre, comparer des surfaces. Utile pour les parcelles et les travaux. Leçon courte (4 pages). | Nécessite des figures et des formules ; l'interface actuelle ne les dessine pas. |
| **41. Premières équations** | 323-330 | Algèbre | Porte d'entrée vers l'algèbre et le secondaire : inconnue, égalité, résolution, problèmes. Textuel et corrigeable. | Abstrait et situé en fin d'année ; peut être difficile pour un premier MVP. |

## 3. Recommandation

### Décision : une seule leçon de mathématiques

Le porteur produit a retenu **une seule leçon de mathématiques** pour le MVP.  
Je recommande **la leçon 5 — La monnaie**.

Pourquoi :

1. **Lien direct avec l'entrepreneuriat** : acheter, vendre, calculer un coût, une recette ou un bénéfice simple.
2. **Contexte local** : francs burundais, billets, prix du marché, monnaie à rendre.
3. **Faisable dans l'application actuelle** : texte, nombres, problèmes courts et QCM, sans figures géométriques.
4. **Leçon courte** : 5 pages dans le guide, donc une charge de production maîtrisable.
5. **Application des décimaux** : elle donne un sens concret aux nombres décimaux et aux opérations.

Pour le MVP, je propose de garder trois objectifs :

- lire et reconnaître les coupures et pièces utilisées au Burundi ;
- effectuer des opérations simples avec des montants en francs burundais ;
- résoudre des problèmes de la vie quotidienne : payer, rendre la monnaie, comparer des prix, calculer un bénéfice simple.

Les exemples du guide utilisent parfois l'euro et le dollar. Ils seront adaptés au BIF, avec des prix locaux plausibles.

### Alternatives si le lien avec l'entrepreneuriat change

- **Leçon 1 — Nombres décimaux** : meilleur socle mathématique pur, mais moins directement entrepreneurial.
- **Leçon 24 — Proportionnalité et pourcentage** : plus proche de la gestion (remises, marges, TVA), mais plus avancée et plus dense.
- **Leçon 34 — Aire et périmètre** : intéressante pour les parcelles, mais elle demande une interface de figures.

## 4. Ce qu'il faut encore

- Le **manuel de l'élève** pour les activités, figures et énoncés exacts.
- Une décision sur le nombre de leçons d'entrepreneuriat à associer.
- Une vérification des droits de réutilisation.
- Une relecture par un enseignant burundais.
- Une adaptation des exemples au contexte burundais (BIF, prix, commerces).
