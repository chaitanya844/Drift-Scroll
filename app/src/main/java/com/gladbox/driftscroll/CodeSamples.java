package com.gladbox.driftscroll;

public final class CodeSamples {
    private CodeSamples() { }
    public static final String[] NAMES = {"Connection test", "Bubble sort", "Selection sort", "Insertion sort", "Binary search", "Factorial", "Custom code"};
    public static final String[] CODE = {
        "# Drift typing test\nprint(123)\n",
        "def bubble_sort(values):\n    result = values.copy()\n    for i in range(len(result)):\n        for j in range(len(result) - i - 1):\n            if result[j] > result[j + 1]:\n                result[j], result[j + 1] = result[j + 1], result[j]\n    return result\n\nprint(bubble_sort([5, 2, 8, 1, 3]))\n",
        "def selection_sort(values):\n    result = values.copy()\n    for i in range(len(result)):\n        smallest = i\n        for j in range(i + 1, len(result)):\n            if result[j] < result[smallest]:\n                smallest = j\n        result[i], result[smallest] = result[smallest], result[i]\n    return result\n\nprint(selection_sort([5, 2, 8, 1, 3]))\n",
        "def insertion_sort(values):\n    result = values.copy()\n    for i in range(1, len(result)):\n        key = result[i]\n        j = i - 1\n        while j >= 0 and result[j] > key:\n            result[j + 1] = result[j]\n            j -= 1\n        result[j + 1] = key\n    return result\n\nprint(insertion_sort([5, 2, 8, 1, 3]))\n",
        "def binary_search(values, target):\n    low = 0\n    high = len(values) - 1\n    while low <= high:\n        middle = (low + high) // 2\n        if values[middle] == target:\n            return middle\n        if values[middle] < target:\n            low = middle + 1\n        else:\n            high = middle - 1\n    return -1\n\nprint(binary_search([1, 2, 3, 5, 8], 5))\n",
        "def factorial(number):\n    if number < 0:\n        raise ValueError('Use a non-negative integer')\n    result = 1\n    for value in range(2, number + 1):\n        result *= value\n    return result\n\nprint(factorial(5))\n",
        "# Enter your Python code here\n"
    };

    public static String normalize(String code) {
        String result = code.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        if (result.trim().isEmpty()) throw new IllegalArgumentException("Choose or enter some code first.");
        for (int i = 0; i < result.length(); i++) {
            char c = result.charAt(i);
            if (c != '\n' && (c < 32 || c > 126))
                throw new IllegalArgumentException("Use plain English letters, numbers and ASCII symbols for remote key typing.");
        }
        return result.endsWith("\n") ? result : result + "\n";
    }
}
