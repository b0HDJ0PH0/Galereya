package ru.hen.tai.data;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;
public class TagItem{public String raw,type,name;public int count;public TagItem(String r,String t,String n,int c){raw=r;type=t;name=n;count=c;}public static TagItem parse(String r){if(r.startsWith("g:"))return new TagItem(r,"g",r.substring(2),0);if(r.startsWith("p:"))return new TagItem(r,"p",r.substring(2),0);if(r.startsWith("w:"))return new TagItem(r,"w",r.substring(2),0);return new TagItem(r,"g",r,0);}}