% Family Tree Program (SWI-Prolog)
% Load:      swipl family.pl
% Demo:      swipl -q -g run_queries -t halt family.pl
%
% Four generations: Arthur & Margaret -> their children -> grandchildren -> great-grandchildren.

% ---------- Facts: gender ----------
male(arthur).   male(robert).  male(james).  male(paul).
male(daniel).   male(oliver).  male(lucas).  male(mark).   male(noah).

female(margaret). female(linda).  female(susan). female(nina).
female(emily).    female(sophie). female(rachel). female(ava). female(mia).

% ---------- Facts: parent(Parent, Child) ----------
% Generation 1 -> 2
parent(arthur, robert).   parent(margaret, robert).
parent(arthur, linda).    parent(margaret, linda).
parent(arthur, james).    parent(margaret, james).
% Generation 2 -> 3
parent(robert, daniel).   parent(susan, daniel).
parent(robert, emily).    parent(susan, emily).
parent(linda, sophie).    parent(paul, sophie).
parent(linda, oliver).    parent(paul, oliver).
parent(james, lucas).     parent(nina, lucas).
% Generation 3 -> 4
parent(daniel, ava).      parent(rachel, ava).
parent(daniel, noah).     parent(rachel, noah).
parent(sophie, mia).      parent(mark, mia).

% ---------- Simple derived relationships ----------
father(F, C) :- parent(F, C), male(F).
mother(M, C) :- parent(M, C), female(M).
child(C, P)  :- parent(P, C).

% ---------- Recursive generation rule ----------
% ancestor_at(A, D, N): A is an ancestor of D exactly N generations up.
% Base case: a parent is 1 generation up. Recursive case: go through a child.
ancestor_at(A, D, 1) :- parent(A, D).
ancestor_at(A, D, N) :- parent(A, C), ancestor_at(C, D, M), N is M + 1.

grandparent(G, C)       :- ancestor_at(G, C, 2).
great_grandparent(G, C) :- ancestor_at(G, C, 3).

% ---------- Siblings and cousins ----------
% Two different people who share at least one parent.
% distinct/2 stops a pair from being reported once per shared parent.
sibling(X, Y) :- distinct(X-Y, (parent(P, X), parent(P, Y), X \== Y)).

brother(B, X) :- sibling(B, X), male(B).
sister(S, X)  :- sibling(S, X), female(S).

% X and Y are cousins if one of X's parents is a sibling of one of Y's parents.
cousin(X, Y) :- distinct(X-Y, (parent(PX, X), parent(PY, Y), sibling(PX, PY))).

aunt_or_uncle(A, N) :- parent(P, N), sibling(A, P).

% ---------- Recursive ancestry ----------
ancestor(A, D) :- parent(A, D).
ancestor(A, D) :- parent(A, C), ancestor(C, D).

descendant(D, A) :- ancestor(A, D).

% ---------- Query helpers: collect every answer into a sorted list ----------
all_of(Template, Goal, List) :- ( setof(Template, Goal, List) -> true ; List = [] ).

children_of(P, L)    :- all_of(C, parent(P, C), L).
siblings_of(P, L)    :- all_of(S, sibling(P, S), L).
cousins_of(P, L)     :- all_of(C, cousin(P, C), L).
grandchildren_of(P, L) :- all_of(C, grandparent(P, C), L).
descendants_of(P, L) :- all_of(D, descendant(D, P), L).
ancestors_of(P, L)   :- all_of(A, ancestor(A, P), L).

% ---------- Demo: run the sample queries and print the answers ----------
show(Label, Goal) :-
    format("~w~n    ", [Label]),
    ( call(Goal) -> format("true~n") ; format("false~n") ).

show_list(Label, Goal, List) :-
    call(Goal),
    format("~w~n    ~w~n", [Label, List]).

run_queries :-
    format("=== Family Tree Queries ===~n"),
    show_list("?- children_of(arthur, L).", children_of(arthur, L1), L1),
    show_list("?- siblings_of(robert, L).", siblings_of(robert, L2), L2),
    show_list("?- siblings_of(daniel, L).", siblings_of(daniel, L3), L3),
    show("?- cousin(daniel, sophie).", cousin(daniel, sophie)),
    show("?- cousin(daniel, emily).    % siblings, not cousins", cousin(daniel, emily)),
    show("?- cousin(ava, mia).         % second cousins", cousin(ava, mia)),
    show_list("?- cousins_of(daniel, L).", cousins_of(daniel, L4), L4),
    show_list("?- grandchildren_of(arthur, L).", grandchildren_of(arthur, L5), L5),
    show("?- great_grandparent(arthur, mia).", great_grandparent(arthur, mia)),
    show_list("?- ancestor_at(arthur, noah, N).", ancestor_at(arthur, noah, N), N),
    show_list("?- descendants_of(arthur, L).", descendants_of(arthur, L6), L6),
    show_list("?- ancestors_of(mia, L).", ancestors_of(mia, L7), L7),
    show_list("?- all_of(A, aunt_or_uncle(A, daniel), L).", all_of(A, aunt_or_uncle(A, daniel), L8), L8),
    show_list("?- children_of(zara, L).    % not in the tree", children_of(zara, L9), L9).
