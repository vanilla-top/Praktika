#include "library.h"
#include <iostream>
#include <fstream>
#include <iomanip>
#include <filesystem>
#include <stdexcept>
using namespace std;

void Library::add_book(const string& title, const string& author) {
    books.push_back({title, author, ""});
    save();
    cout << "Добавлена книга №" << books.size() << '\n';
}
