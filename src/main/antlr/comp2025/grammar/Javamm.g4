grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

CLASS : 'class' ;
INT : 'int' ;
STATIC : 'static' ;
STRING : 'String' ;
PUBLIC : 'public' ;
RETURN : 'return' ;
BOOLEAN : 'boolean' ;
VOID : 'void' ;
TRUE : 'true' ;
FALSE : 'false' ;
THIS : 'this' ;
NEW : 'new' ;
NULL : 'null' ;

IF : 'if' ;
ELSE : 'else' ;
WHILE : 'while' ;

PLUS : '+' ;
MULT : '*' ;
MINUS : '-' ;
DIV : '/' ;

LPAREN : '(' ;
RPAREN : ')' ;
LBRACE : '{' ;
RBRACE : '}' ;
LSQUARE : '[' ;
RSQUARE : ']' ;
SEMICOLON : ';' ;
ASSIGN : '=' ;
DOT : '.' ;

AND : '&&' ;
OR : '||' ;
EQ : '==' ;
NEQ : '!=' ;
LT : '<' ;
LEQ : '<=' ;
GT : '>' ;
GEQ : '>=' ;
EXCLAMATION : '!' ;

INTEGER : [0-9]+ ;
ID : [a-zA-Z_][a-zA-Z_0-9]* ;

COMMENT : '//' ~[\r\n]* -> skip ;
COMMENT_MULT : '/*' .*? '*/' -> skip ;

WS : [ \t\n\r\f]+ -> skip ;


program
    : importDecl* classDecl EOF
    ;

importDecl
    : 'import' ID (DOT ID)* SEMICOLON
    ;

classDecl
    : CLASS name=ID ('extends' parent=ID)? LBRACE (varDecl)* methodDecl* RBRACE
    ;

varDecl
    : type name=ID SEMICOLON
    ;

type
    : INT
    | INT DOT DOT DOT
    | INT LSQUARE RSQUARE
    | BOOLEAN
    | STRING
    | name = ID
    ;

methodDecl locals[boolean isPublic=false]
    : (PUBLIC)? param LPAREN (param (',' param)*)? RPAREN LBRACE (varDecl)* stmt* RBRACE
    | (PUBLIC)? STATIC VOID name=ID LPAREN STRING LSQUARE RSQUARE name=ID RPAREN LBRACE (varDecl)* stmt* RBRACE
    ;

param
    : type name=ID
    ;

stmt
    : LBRACE (stmt)* RBRACE                         #BlockStmt
    | IF LPAREN expr RPAREN stmt (ELSE stmt)?       #IfStmt
    | WHILE LPAREN expr RPAREN stmt                 #WhileStmt
    | RETURN expr SEMICOLON                         #ReturnStmt
    | expr SEMICOLON                                #ExprStmt
    | ID ASSIGN expr SEMICOLON                      #AssignStmt
    | ID LSQUARE expr RSQUARE ASSIGN expr SEMICOLON #ArrayAssignStmt
    ;

expr
    : expr op=(PLUS | MINUS) expr                   #BinaryOp
    | expr op=(MULT | DIV) expr                     #BinaryOp
    | expr op=(EQ | NEQ | LT | LEQ | GT | GEQ) expr #BooleanOP
    | expr op=(AND | OR) expr                       #BooleanOP
    | expr (LSQUARE expr RSQUARE)+                  #ArrayAccess
    | expr DOT ID LPAREN (expr (',' expr)*)? RPAREN #MethodCall
    | expr DOT ID                                   #PropertyAccess
    | NEW ID LPAREN RPAREN                          #NewObject
    | NEW type LSQUARE expr RSQUARE                 #NewArray
    | EXCLAMATION expr                              #Not
    | LSQUARE (expr (',' expr)*)? RSQUARE           #Array
    | value = INTEGER                               #Integer
    | value = TRUE                                  #Boolean
    | value = FALSE                                 #Boolean
    | value = NULL                                  #Null
    | name = ID                                     #Identifier
    | LPAREN expr RPAREN                            #Parentheses
    | THIS                                          #This
    ;

