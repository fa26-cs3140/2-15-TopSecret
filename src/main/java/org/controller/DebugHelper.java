package org.controller;

// This is a helper class with some useful debug functions I've created. 
public class DebugHelper
{
    // Prints out a message but also includes the name of the
    // method it printed out from
    public static void debugPrintln(Object obj)
    {
        // Pop 2 to acount for depth
        String currentMethod = Thread.currentThread().getStackTrace()[2].getMethodName();
        String currentClass = Thread.currentThread().getStackTrace()[2].getClassName();
        if (obj == null) System.out.println("[at %s: %s()]: null".formatted(currentClass, currentMethod));
        else System.out.println("[at %s: %s()]: ".formatted(currentClass, currentMethod) + obj.toString());
    }

    public static void debugPrintArray(Object[] arr)
    {
        String currentMethod = Thread.currentThread().getStackTrace()[2].getMethodName();
        String currentClass = Thread.currentThread().getStackTrace()[2].getClassName();
        if (arr == null) System.out.println("[at %s: %s()]: null".formatted(currentClass, currentMethod));
        else {
            for (int i = 0; i < arr.length; i++)
            {
                System.out.println("[at %s: %s()]:".formatted(currentClass, currentMethod) + i + " : "+ arr[i].toString());
            }
        }
    }
}
