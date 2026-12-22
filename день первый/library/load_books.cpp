#include "library.h"
#include <iostream>
#include <fstream>
#include <iomanip>
#include <filesystem>
#include <stdexcept>
using namespace std;

Library::Library() {
    if (!filesystem::exists("books.txt")) return;
    ifstream file("books.txt");
    if (!file) throw runtime_error("Не удалось открыть каталог.");
    Book b;
    while (file >> ws && !file.eof()) {
        if (!(file >> quoted(b.title) >> quoted(b.author) >> quoted(b.reader)))
            throw runtime_error("Повреждён файл каталога.");
        books.push_back(b);
    }
}
